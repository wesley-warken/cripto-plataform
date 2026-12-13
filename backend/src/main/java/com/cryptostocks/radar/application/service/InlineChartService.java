package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort;
import com.cryptostocks.radar.application.port.out.OhlcvRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.BollingerSeriesResult;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.RsiSeriesResult;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.model.RadarAsset;
import com.cryptostocks.radar.domain.service.AdaptiveDecimalPrecisionPolicy;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.FxRatePort;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

/**
 * Serves the shared QuickChartModal (002 Radar + 003 Monitor) with OHLCV + Volume +
 * RSI(14)/RSI-MA(14) + optional Bollinger(20, 2.0) overlay across 30m/1h/4h/1d/1w.
 */
@Service
public class InlineChartService implements GetInlineChartUseCase {

    private static final String CACHE_INLINE_CHART = "radar:inline-chart";
    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal BB_MULTIPLIER = new BigDecimal("2");

    private final RadarSnapshotRepositoryPort snapshotRepository;
    private final OhlcvRepositoryPort ohlcvRepository;
    private final BinanceMarketPort binanceMarket;
    private final TechnicalSeriesPort technicalSeries;
    private final CurrencyPreferencePort currencyPreferencePort;
    private final FxRatePort fxRatePort;
    private final CacheManager cacheManager;
    private final Clock clock;
    private final AdaptiveDecimalPrecisionPolicy precisionPolicy = new AdaptiveDecimalPrecisionPolicy();

    public InlineChartService(
        RadarSnapshotRepositoryPort snapshotRepository,
        OhlcvRepositoryPort ohlcvRepository,
        BinanceMarketPort binanceMarket,
        TechnicalSeriesPort technicalSeries,
        CurrencyPreferencePort currencyPreferencePort,
        FxRatePort fxRatePort,
        CacheManager cacheManager,
        Clock clock
    ) {
        this.snapshotRepository = snapshotRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.binanceMarket = binanceMarket;
        this.technicalSeries = technicalSeries;
        this.currencyPreferencePort = currencyPreferencePort;
        this.fxRatePort = fxRatePort;
        this.cacheManager = cacheManager;
        this.clock = clock;
    }

    @Override
    public InlineChartResult getInlineChart(
        String rawSymbol,
        RadarTimeframe timeframe,
        List<ChartOverlay> overlays,
        CurrencyCode requestedCurrency,
        int limit
    ) {
        String symbol = rawSymbol != null ? rawSymbol.trim().toUpperCase(Locale.ROOT) : "";
        RadarTimeframe effectiveTf = timeframe != null ? timeframe : RadarTimeframe.H4;
        int boundedLimit = Math.max(50, Math.min(300, limit));
        List<ChartOverlay> activeOverlays = overlays == null ? List.of() : overlays.stream().distinct().toList();

        CurrencyCode currency = requestedCurrency != null
            ? requestedCurrency
            : currencyPreferencePort.currentPreferredCurrency();
        if (currency == null) {
            currency = CurrencyCode.USD;
        }

        String cacheKey = symbol + ":" + effectiveTf.code() + ":" + currency.name() + ":" + boundedLimit + ":"
            + activeOverlays.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        Cache cache = cacheManager.getCache(CACHE_INLINE_CHART);
        if (cache != null) {
            InlineChartResult cached = cache.get(cacheKey, InlineChartResult.class);
            if (cached != null) {
                return cached;
            }
        }

        RadarAsset asset = snapshotRepository.findAssetBySymbol(symbol)
            .orElseThrow(() -> new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Ativo Cripto Não Encontrado",
                "O ativo " + symbol + " não pertence ao universo monitorado do Radar Cripto."
            ));

        // Fetch extra warmup bars so RSI(14)+MA(14) and Bollinger(20) are populated across the visible window
        int fetchLimit = boundedLimit + 35;
        List<OhlcvCandle> candles = ohlcvRepository.findLatestCandlesAsc(symbol, effectiveTf, fetchLimit);
        boolean stale = false;

        if ((effectiveTf == RadarTimeframe.M30 || candles.size() < 30) && asset.binanceSymbol() != null) {
            List<OhlcvCandle> live = binanceMarket.fetchKlines(symbol, asset.binanceSymbol(), effectiveTf, fetchLimit);
            if (!live.isEmpty()) {
                candles = live;
            } else if (!candles.isEmpty()) {
                stale = true;
            }
        }

        BigDecimal fxRate = resolveFxRate(currency);
        RsiSeriesResult rsiResult = technicalSeries.calculateRsiSeries(candles, 14, 14);
        boolean includeBollinger = activeOverlays.contains(ChartOverlay.BOLLINGER);
        BollingerSeriesResult bbResult = includeBollinger
            ? technicalSeries.calculateBollingerSeries(candles, 20, BB_MULTIPLIER)
            : null;

        int start = Math.max(0, candles.size() - boundedLimit);
        List<CandlePoint> candlePoints = new ArrayList<>(candles.size() - start);
        List<RsiPoint> rsiPoints = new ArrayList<>(candles.size() - start);
        List<BollingerPoint> bbPoints = includeBollinger ? new ArrayList<>(candles.size() - start) : List.of();

        for (int i = start; i < candles.size(); i++) {
            OhlcvCandle c = candles.get(i);
            candlePoints.add(new CandlePoint(
                c.openTime(),
                convert(c.openPrice(), fxRate),
                convert(c.highPrice(), fxRate),
                convert(c.lowPrice(), fxRate),
                convert(c.closePrice(), fxRate),
                convert(c.volumeQuoteUsd(), fxRate)
            ));
            BigDecimal rsiVal = i < rsiResult.rsiValues().size() ? rsiResult.rsiValues().get(i) : null;
            BigDecimal rsiMaVal = i < rsiResult.rsiMaValues().size() ? rsiResult.rsiMaValues().get(i) : null;
            rsiPoints.add(new RsiPoint(c.openTime(), rsiVal, rsiMaVal));

            if (includeBollinger && bbResult != null) {
                BigDecimal upper = i < bbResult.upperValues().size() ? convert(bbResult.upperValues().get(i), fxRate) : null;
                BigDecimal middle = i < bbResult.middleValues().size() ? convert(bbResult.middleValues().get(i), fxRate) : null;
                BigDecimal lower = i < bbResult.lowerValues().size() ? convert(bbResult.lowerValues().get(i), fxRate) : null;
                bbPoints.add(new BollingerPoint(c.openTime(), upper, middle, lower));
            }
        }

        BigDecimal displayRefPrice = convert(asset.currentPriceUsd(), fxRate);
        int decimalPlaces = precisionPolicy.resolveDecimalPlaces(displayRefPrice);
        Instant asOf = !candles.isEmpty() ? candles.get(candles.size() - 1).ingestedAt() : asset.quoteAsOf();
        if (asOf == null) {
            asOf = Instant.now(clock);
        }
        RadarFreshnessStatus status = candles.isEmpty()
            ? RadarFreshnessStatus.UNAVAILABLE
            : (stale ? RadarFreshnessStatus.STALE : RadarFreshnessStatus.FRESH);

        InlineChartResult result = new InlineChartResult(
            asset.symbol(),
            asset.name(),
            asset.marketCapRank(),
            effectiveTf,
            currency,
            decimalPlaces,
            List.copyOf(candlePoints),
            List.copyOf(rsiPoints),
            activeOverlays,
            includeBollinger ? List.copyOf(bbPoints) : null,
            asOf,
            stale,
            status,
            RadarConstants.NON_ADVISORY_NOTICE
        );
        if (cache != null) {
            cache.put(cacheKey, result);
        }
        return result;
    }

    private BigDecimal resolveFxRate(CurrencyCode currency) {
        if (currency == CurrencyCode.USD) {
            return BigDecimal.ONE;
        }
        try {
            FxRatePort.FxRateSnapshot fx = fxRatePort.getLatestRate(CurrencyCode.USD, currency);
            if (fx != null && fx.rate() != null && fx.rate().signum() > 0) {
                return fx.rate();
            }
        } catch (RuntimeException ignored) {
            // Fall back safely to 1.0
        }
        return BigDecimal.ONE;
    }

    private BigDecimal convert(BigDecimal usdValue, BigDecimal fxRate) {
        if (usdValue == null) {
            return null;
        }
        if (fxRate.compareTo(BigDecimal.ONE) == 0) {
            return usdValue;
        }
        return usdValue.multiply(fxRate, MC).setScale(8, RoundingMode.HALF_EVEN);
    }
}
