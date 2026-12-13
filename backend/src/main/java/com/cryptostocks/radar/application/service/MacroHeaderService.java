package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarMacroUpdatedEvent;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase;
import com.cryptostocks.radar.application.port.in.RunMacroRefreshUseCase;
import com.cryptostocks.radar.application.port.out.CoinGeckoMarketPort;
import com.cryptostocks.radar.application.port.out.CoinGeckoMarketPort.GlobalCryptoStats;
import com.cryptostocks.radar.application.port.out.MacroDataSourcePort;
import com.cryptostocks.radar.application.port.out.MacroDataSourcePort.FearGreedReading;
import com.cryptostocks.radar.application.port.out.MacroDataSourcePort.MacroSeriesReading;
import com.cryptostocks.radar.application.port.out.MacroIndicatorRepositoryPort;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.service.MacroClassificationPolicy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Manages the 4 persistent Macro Header indicators (15m cadence) with per-indicator
 * fault isolation (FR-001, FR-002). All external HTTP calls execute strictly outside DB transactions.
 */
@Service
public class MacroHeaderService implements GetMacroHeaderUseCase, RunMacroRefreshUseCase {

    private static final String CACHE_MACRO = "radar:macro";
    private static final String CACHE_KEY_HEADER = "header";

    private final MacroIndicatorRepositoryPort macroRepository;
    private final MacroDataSourcePort macroDataSource;
    private final CoinGeckoMarketPort coinGeckoMarket;
    private final TechnicalSeriesPort technicalSeries;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;
    private final CacheManager cacheManager;
    private final Clock clock;
    private final MacroClassificationPolicy classificationPolicy = new MacroClassificationPolicy();

    public MacroHeaderService(
        MacroIndicatorRepositoryPort macroRepository,
        MacroDataSourcePort macroDataSource,
        CoinGeckoMarketPort coinGeckoMarket,
        TechnicalSeriesPort technicalSeries,
        ApplicationEventPublisher eventPublisher,
        TransactionOperations transactionOperations,
        CacheManager cacheManager,
        Clock clock
    ) {
        this.macroRepository = macroRepository;
        this.macroDataSource = macroDataSource;
        this.coinGeckoMarket = coinGeckoMarket;
        this.technicalSeries = technicalSeries;
        this.eventPublisher = eventPublisher;
        this.transactionOperations = transactionOperations;
        this.cacheManager = cacheManager;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public MacroHeaderResult getMacroHeader() {
        Cache cache = cacheManager.getCache(CACHE_MACRO);
        if (cache != null) {
            MacroHeaderResult cached = cache.get(CACHE_KEY_HEADER, MacroHeaderResult.class);
            if (cached != null) {
                return cached;
            }
        }
        List<MacroIndicator> indicators = macroRepository.findAllOrdered();
        Instant asOf = resolveLatestAsOf(indicators);
        MacroHeaderResult result = new MacroHeaderResult(
            indicators,
            RadarConstants.MACRO_CADENCE_MINUTES,
            asOf,
            RadarConstants.NON_ADVISORY_NOTICE
        );
        if (cache != null) {
            cache.put(CACHE_KEY_HEADER, result);
        }
        return result;
    }

    @Override
    public List<MacroIndicator> refreshAllMacroIndicators() {
        Instant now = Instant.now(clock);

        // 1. Perform all outbound HTTP fetches strictly OUTSIDE any DB transaction
        Optional<FearGreedReading> fgOpt = safeFetch(() -> macroDataSource.fetchFearAndGreed());
        Optional<GlobalCryptoStats> globalOpt = safeFetch(() -> coinGeckoMarket.fetchGlobalStats());
        Optional<MacroSeriesReading> usdOpt = safeFetch(() -> macroDataSource.fetchUsdIndexSeries());
        Optional<MacroSeriesReading> goldOpt = safeFetch(() -> macroDataSource.fetchGoldSeries());

        // 2. Persist state transitions and publish RadarMacroUpdatedEvent atomically
        List<MacroIndicator> updated = transactionOperations.execute(_ -> {
            Map<MacroIndicatorKey, MacroIndicator> existing = new EnumMap<>(MacroIndicatorKey.class);
            for (MacroIndicator ind : macroRepository.findAllOrdered()) {
                existing.put(ind.indicatorKey(), ind);
            }

            Set<MacroIndicatorKey> refreshed = EnumSet.noneOf(MacroIndicatorKey.class);
            Set<MacroIndicatorKey> degraded = EnumSet.noneOf(MacroIndicatorKey.class);
            List<MacroIndicator> savedList = new ArrayList<>(4);

            // BTC_DAILY_SENTIMENT
            MacroIndicator fgCurrent = existing.getOrDefault(
                MacroIndicatorKey.BTC_DAILY_SENTIMENT,
                defaultUnavailable(MacroIndicatorKey.BTC_DAILY_SENTIMENT, "Sentimento Diário do Bitcoin", "INDEX_0_100")
            );
            MacroIndicator fgNext;
            if (fgOpt.isPresent()) {
                FearGreedReading fg = fgOpt.get();
                String cls = classificationPolicy.classifyFearAndGreed(fg.value());
                fgNext = fgCurrent.markFresh(fg.value(), cls, null, fg.sourceProvider(), fg.observedAt());
                macroRepository.recordHistory(MacroIndicatorKey.BTC_DAILY_SENTIMENT, fg.observedAt(), fg.value(), cls, fg.sourceProvider());
                refreshed.add(MacroIndicatorKey.BTC_DAILY_SENTIMENT);
            } else {
                fgNext = fgCurrent.markDegraded(now, "UPSTREAM_UNAVAILABLE");
                degraded.add(MacroIndicatorKey.BTC_DAILY_SENTIMENT);
            }
            savedList.add(macroRepository.save(fgNext));

            // BTC_DOMINANCE
            MacroIndicator domCurrent = existing.getOrDefault(
                MacroIndicatorKey.BTC_DOMINANCE,
                defaultUnavailable(MacroIndicatorKey.BTC_DOMINANCE, "Dominância do Bitcoin (%)", "PERCENT")
            );
            MacroIndicator domNext;
            if (globalOpt.isPresent()) {
                GlobalCryptoStats g = globalOpt.get();
                domNext = domCurrent.markFresh(g.btcDominancePct(), null, g.marketCapChangePct24h(), "COINGECKO", g.observedAt());
                macroRepository.recordHistory(MacroIndicatorKey.BTC_DOMINANCE, g.observedAt(), g.btcDominancePct(), null, "COINGECKO");
                refreshed.add(MacroIndicatorKey.BTC_DOMINANCE);
            } else {
                domNext = domCurrent.markDegraded(now, "UPSTREAM_UNAVAILABLE");
                degraded.add(MacroIndicatorKey.BTC_DOMINANCE);
            }
            savedList.add(macroRepository.save(domNext));

            // USD_TREND
            MacroIndicator usdCurrent = existing.getOrDefault(
                MacroIndicatorKey.USD_TREND,
                defaultUnavailable(MacroIndicatorKey.USD_TREND, "Tendência do Dólar (USD)", "INDEX_POINTS")
            );
            MacroIndicator usdNext = applySeriesIndicator(
                MacroIndicatorKey.USD_TREND, usdCurrent, usdOpt, now, refreshed, degraded
            );
            savedList.add(macroRepository.save(usdNext));

            // GOLD_TREND
            MacroIndicator goldCurrent = existing.getOrDefault(
                MacroIndicatorKey.GOLD_TREND,
                defaultUnavailable(MacroIndicatorKey.GOLD_TREND, "Tendência do Ouro", "USD_OZ")
            );
            MacroIndicator goldNext = applySeriesIndicator(
                MacroIndicatorKey.GOLD_TREND, goldCurrent, goldOpt, now, refreshed, degraded
            );
            savedList.add(macroRepository.save(goldNext));

            eventPublisher.publishEvent(new RadarMacroUpdatedEvent(now, refreshed, degraded));
            return List.copyOf(savedList);
        });

        Cache cache = cacheManager.getCache(CACHE_MACRO);
        if (cache != null) {
            cache.clear();
        }
        return updated != null ? updated : List.of();
    }

    private MacroIndicator applySeriesIndicator(
        MacroIndicatorKey key,
        MacroIndicator current,
        Optional<MacroSeriesReading> readingOpt,
        Instant now,
        Set<MacroIndicatorKey> refreshed,
        Set<MacroIndicatorKey> degraded
    ) {
        if (readingOpt.isEmpty()) {
            degraded.add(key);
            return current.markDegraded(now, "UPSTREAM_UNAVAILABLE");
        }
        MacroSeriesReading reading = readingOpt.get();
        TrendLevel trend = computeTrendFromCloses(key.name(), reading.dailyClosesAsc(), now);
        String cls = trend.name();
        macroRepository.recordHistory(key, reading.observedAt(), reading.latestPrice(), cls, reading.sourceProvider());
        refreshed.add(key);
        return current.markFresh(
            reading.latestPrice(),
            cls,
            reading.changePct24h(),
            reading.sourceProvider(),
            reading.observedAt()
        );
    }

    private TrendLevel computeTrendFromCloses(String symbol, List<BigDecimal> closes, Instant now) {
        if (closes == null || closes.isEmpty()) {
            return TrendLevel.NEUTRA;
        }
        List<OhlcvCandle> syntheticCandles = new ArrayList<>(closes.size());
        Instant base = now.minusSeconds((long) closes.size() * 86_400L);
        for (int i = 0; i < closes.size(); i++) {
            BigDecimal px = closes.get(i);
            Instant open = base.plusSeconds((long) i * 86_400L);
            syntheticCandles.add(new OhlcvCandle(
                symbol, RadarTimeframe.D1, open, open.plusSeconds(86_400L),
                px, px, px, px, BigDecimal.ZERO, BigDecimal.ZERO, true, "SYNTHETIC_STABLE", now
            ));
        }
        BigDecimal latest = closes.get(closes.size() - 1);
        BigDecimal ema9 = technicalSeries.calculateLatestEma(syntheticCandles, 9);
        BigDecimal ema21 = technicalSeries.calculateLatestEma(syntheticCandles, 21);
        BigDecimal ema50 = technicalSeries.calculateLatestEma(syntheticCandles, 50);
        BigDecimal rsi14 = technicalSeries.calculateRsiSeries(syntheticCandles, 14, 14).latestRsi();
        return classificationPolicy.classifyMacroTrend(latest, ema9, ema21, ema50, rsi14);
    }

    private Instant resolveLatestAsOf(List<MacroIndicator> indicators) {
        Instant latest = null;
        for (MacroIndicator ind : indicators) {
            if (ind.sourceAsOf() != null && (latest == null || ind.sourceAsOf().isAfter(latest))) {
                latest = ind.sourceAsOf();
            }
        }
        return latest != null ? latest : Instant.now(clock);
    }

    private MacroIndicator defaultUnavailable(MacroIndicatorKey key, String label, String unit) {
        return new MacroIndicator(
            key, label, null, unit, null, null, RadarFreshnessStatus.UNAVAILABLE, null, null, null, null
        );
    }

    private <T> Optional<T> safeFetch(java.util.function.Supplier<Optional<T>> supplier) {
        try {
            return supplier.get();
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }
}
