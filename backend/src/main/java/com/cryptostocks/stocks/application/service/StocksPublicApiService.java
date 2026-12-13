package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotRepository;
import com.cryptostocks.stocks.api.StockDailyOhlcvDto;
import com.cryptostocks.stocks.api.StockSearchResultDto;
import com.cryptostocks.stocks.api.StockSpotQuoteDto;
import com.cryptostocks.stocks.api.StocksQuotePort;
import com.cryptostocks.stocks.api.UsMarketSessionStatusDto;
import com.cryptostocks.stocks.api.UsStockBubbleItemDto;
import com.cryptostocks.stocks.api.UsStocksMarketDataPort;
import com.cryptostocks.stocks.api.UsStocksUniverseSnapshotDto;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalQuoteRecord;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import com.cryptostocks.stocks.domain.service.FundamentalMetricEvaluator;
import com.cryptostocks.stocks.domain.service.LiquidityClassifier;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar.SessionEvaluation;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Public Spring Modulith API implementation serving 001 Portfolio, 005 Bubble, and 006 Technical Analysis
 * strictly from persisted st_* snapshots and Single Source of Truth st_us_market_holiday (zero duplicated HTTP).
 */
@Service
public class StocksPublicApiService implements StocksQuotePort, UsStocksMarketDataPort {

    private final StockInstrumentRepository instrumentRepository;
    private final StockQuoteSnapshotRepository quoteRepository;
    private final StockOhlcvDailyRepository ohlcvRepository;
    private final StocksReadModelSupport support;
    private final StocksExternalMarketGatewayPort marketGateway;
    private final UsMarketCalendar marketCalendar;
    private final FundamentalMetricEvaluator metricEvaluator;
    private final LiquidityClassifier liquidityClassifier;
    private final TextSanitizerPort textSanitizer;
    private final TransactionOperations transactionOperations;
    private final Clock clock;

    public StocksPublicApiService(
        StockInstrumentRepository instrumentRepository,
        StockQuoteSnapshotRepository quoteRepository,
        StockOhlcvDailyRepository ohlcvRepository,
        StocksReadModelSupport support,
        StocksExternalMarketGatewayPort marketGateway,
        UsMarketCalendar marketCalendar,
        FundamentalMetricEvaluator metricEvaluator,
        LiquidityClassifier liquidityClassifier,
        TextSanitizerPort textSanitizer,
        TransactionOperations transactionOperations,
        Clock clock
    ) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.support = support;
        this.marketGateway = marketGateway;
        this.marketCalendar = marketCalendar;
        this.metricEvaluator = metricEvaluator;
        this.liquidityClassifier = liquidityClassifier;
        this.textSanitizer = textSanitizer;
        this.transactionOperations = transactionOperations;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, StockSpotQuoteDto> getLatestQuotes(Collection<String> tickers) {
        if (tickers == null || tickers.isEmpty()) {
            return Map.of();
        }
        List<String> normalized = tickers.stream()
            .filter(t -> t != null && !t.isBlank())
            .map(t -> t.trim().toUpperCase(Locale.ROOT))
            .distinct()
            .toList();
        if (normalized.isEmpty()) {
            return Map.of();
        }
        FreshnessView freshness = support.loadFreshness("MARKET", CadenceTier.INTRADAY_15M);
        Map<String, StockInstrumentEntity> instruments = instrumentRepository.findByTickerIn(normalized).stream()
            .collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));
        Map<String, StockSpotQuoteDto> result = new LinkedHashMap<>();
        for (StockQuoteSnapshotEntity q : quoteRepository.findByTickerIn(normalized)) {
            StockInstrumentEntity inst = instruments.get(q.getTicker());
            if (inst == null) {
                continue;
            }
            result.put(q.getTicker(), new StockSpotQuoteDto(
                q.getTicker(),
                inst.getCompanyName(),
                inst.getSectorCode().name(),
                q.getPriceUsd(),
                q.getDailyChangePct(),
                q.getMarketCapUsd(),
                q.getMarketStatus().name(),
                q.getQuoteAsOf(),
                freshness.stale()
            ));
        }
        return Map.copyOf(result);
    }

    @Override
    @Cacheable(cacheNames = "stocks:on-demand-quote", key = "#ticker == null ? '' : #ticker.trim().toUpperCase()")
    public Optional<StockSpotQuoteDto> getOrFetchQuoteOnDemand(String ticker) {
        if (ticker == null || ticker.isBlank()) {
            return Optional.empty();
        }
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        if (!StocksConstants.TICKER_PATTERN.matcher(normalized).matches()) {
            return Optional.empty();
        }
        Map<String, StockSpotQuoteDto> local = transactionOperations.execute(_ -> getLatestQuotes(List.of(normalized)));
        if (local != null && local.containsKey(normalized)) {
            return Optional.of(local.get(normalized));
        }

        // HTTP call strictly OUTSIDE any database transaction
        Optional<ExternalQuoteRecord> fetchedOpt = marketGateway.fetchOnDemandQuote(normalized);
        if (fetchedOpt.isEmpty()) {
            return Optional.empty();
        }
        ExternalQuoteRecord rec = fetchedOpt.get();
        Instant now = Instant.now(clock);
        UsMarketSessionStatusDto session = getUsMarketSessionStatus(now);
        MarketSessionState sessionState = MarketSessionState.valueOf(session.sessionState());

        return transactionOperations.execute(_ -> {
            StockInstrumentEntity inst = instrumentRepository.findById(normalized).orElseGet(() ->
                new StockInstrumentEntity(
                    normalized,
                    textSanitizer.toStrictPlainText(rec.companyName(), 180),
                    null,
                    rec.exchange(),
                    SectorCode.INFORMATION_TECHNOLOGY,
                    SectorCode.INFORMATION_TECHNOLOGY.displayNamePt(),
                    null,
                    null,
                    false,
                    null,
                    true,
                    now,
                    now,
                    now
                )
            );
            inst.setLastOnDemandRequestedAt(now);
            inst.setUpdatedAt(now);
            instrumentRepository.save(inst);

            BigDecimal dollarVol = rec.priceUsd().multiply(rec.dailyVolume());
            StockQuoteSnapshotEntity snap = new StockQuoteSnapshotEntity(
                normalized,
                rec.priceUsd(),
                rec.previousCloseUsd(),
                rec.dailyChangePct(),
                liquidityClassifier.classifyDirection(rec.dailyChangePct()),
                rec.dailyVolume(),
                rec.avgVolume30d(),
                dollarVol,
                rec.marketCapUsd(),
                liquidityClassifier.classifyTier(rec.marketCapUsd()),
                liquidityClassifier.isLowLiquidityWarning(rec.marketCapUsd(), dollarVol),
                null,
                null,
                null,
                null,
                rec.peRatio(),
                null,
                rec.high52wUsd(),
                rec.low52wUsd(),
                metricEvaluator.computeOscillation1yPct(rec.high52wUsd(), rec.low52wUsd()),
                metricEvaluator.computeDistanceFromHighPct(rec.priceUsd(), rec.high52wUsd()),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                rec.dividendYieldPct(),
                sessionState,
                rec.quoteAsOf(),
                null,
                null
            );
            quoteRepository.save(snap);
            return Optional.of(new StockSpotQuoteDto(
                normalized,
                inst.getCompanyName(),
                inst.getSectorCode().name(),
                snap.getPriceUsd(),
                snap.getDailyChangePct(),
                snap.getMarketCapUsd(),
                snap.getMarketStatus().name(),
                snap.getQuoteAsOf(),
                false
            ));
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockSearchResultDto> searchUsStocks(String query, int limit) {
        String clean = textSanitizer.toStrictPlainText(query == null ? "" : query, 60);
        if (clean.isBlank()) {
            return List.of();
        }
        int clamped = Math.max(1, Math.min(25, limit));
        List<StockInstrumentEntity> found = instrumentRepository.searchByTickerOrName(clean, PageRequest.of(0, clamped));
        Map<String, StockQuoteSnapshotEntity> quotes = quoteRepository.findByTickerIn(
            found.stream().map(StockInstrumentEntity::getTicker).toList()
        ).stream().collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));

        return found.stream()
            .map(i -> {
                StockQuoteSnapshotEntity q = quotes.get(i.getTicker());
                return new StockSearchResultDto(
                    i.getTicker(),
                    i.getCompanyName(),
                    i.getExchange(),
                    i.getSectorNamePt(),
                    i.isTop200(),
                    q != null ? q.getPriceUsd() : null
                );
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UsStocksUniverseSnapshotDto getTop200BubbleSnapshot() {
        Instant now = Instant.now(clock);
        UsMarketSessionStatusDto session = getUsMarketSessionStatus(now);
        FreshnessView freshness = support.loadFreshness("MARKET", CadenceTier.INTRADAY_15M);

        List<StockInstrumentEntity> top200 = instrumentRepository.findByTop200TrueAndActiveTrueOrderByMarketCapRankAsc();
        Map<String, StockQuoteSnapshotEntity> quotes = quoteRepository.findByTickerIn(
            top200.stream().map(StockInstrumentEntity::getTicker).toList()
        ).stream().collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));

        List<UsStockBubbleItemDto> items = new ArrayList<>();
        int fallbackRank = 1;
        Instant latestAsOf = freshness.lastValidAsOfUtc();
        for (StockInstrumentEntity inst : top200) {
            StockQuoteSnapshotEntity q = quotes.get(inst.getTicker());
            if (q == null) {
                continue;
            }
            if (latestAsOf == null || q.getQuoteAsOf().isAfter(latestAsOf)) {
                latestAsOf = q.getQuoteAsOf();
            }
            int rank = inst.getMarketCapRank() != null ? inst.getMarketCapRank() : fallbackRank;
            fallbackRank++;
            items.add(new UsStockBubbleItemDto(
                rank,
                inst.getTicker(),
                inst.getCompanyName(),
                inst.getSectorCode().name(),
                q.getPriceUsd(),
                q.getMarketCapUsd(),
                q.getChange1hPct(),
                q.getDailyChangePct(),
                q.getChange1wPct(),
                q.getChange1mPct(),
                metricEvaluator.computeMarketCapDeltaUsd(q.getMarketCapUsd(), q.getChange1hPct()),
                metricEvaluator.computeMarketCapDeltaUsd(q.getMarketCapUsd(), q.getDailyChangePct()),
                metricEvaluator.computeMarketCapDeltaUsd(q.getMarketCapUsd(), q.getChange1wPct()),
                metricEvaluator.computeMarketCapDeltaUsd(q.getMarketCapUsd(), q.getChange1mPct())
            ));
        }

        Map<LocalDate, UsMarketHoliday> holidays = support.loadHolidayMap();
        LocalDate lastCompleted = session.previousCompletedTradingDate();
        Instant lastRegularCloseUtc = ZonedDateTime.of(
            lastCompleted,
            marketCalendar.regularCloseTimeEt(lastCompleted, holidays),
            StocksConstants.NY_ZONE
        ).toInstant();

        return new UsStocksUniverseSnapshotDto(
            items,
            session,
            lastRegularCloseUtc,
            latestAsOf != null ? latestAsOf : now,
            freshness.stale()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockDailyOhlcvDto> getDailyOhlcvHistory(String ticker, LocalDate fromDate, LocalDate toDate) {
        if (ticker == null || ticker.isBlank()) {
            return List.of();
        }
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now(clock);
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusYears(5);
        return ohlcvRepository.findByTickerAndDateRange(normalized, effectiveFrom, effectiveTo).stream()
            .map(this::toPublicOhlcv)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<StockDailyOhlcvDto>> getTop200DailyOhlcvBatch(int tradingDays) {
        int safeDays = Math.max(1, Math.min(1500, tradingDays));
        List<String> tickers = instrumentRepository.findByTop200TrueAndActiveTrueOrderByMarketCapRankAsc().stream()
            .map(StockInstrumentEntity::getTicker)
            .toList();
        if (tickers.isEmpty()) {
            return Map.of();
        }
        // Calendar lookback buffer (~1.6x trading days)
        LocalDate fromDate = LocalDate.now(clock).minusDays((long) (safeDays * 1.6) + 14L);
        List<StockOhlcvDailyEntity> rows = ohlcvRepository.findBatchSince(tickers, fromDate);
        Map<String, List<StockDailyOhlcvDto>> grouped = new LinkedHashMap<>();
        for (StockOhlcvDailyEntity row : rows) {
            grouped.computeIfAbsent(row.getId().getTicker(), _ -> new ArrayList<>()).add(toPublicOhlcv(row));
        }
        Map<String, List<StockDailyOhlcvDto>> trimmed = new LinkedHashMap<>();
        for (Map.Entry<String, List<StockDailyOhlcvDto>> entry : grouped.entrySet()) {
            List<StockDailyOhlcvDto> list = entry.getValue();
            if (list.size() > safeDays) {
                trimmed.put(entry.getKey(), List.copyOf(list.subList(list.size() - safeDays, list.size())));
            } else {
                trimmed.put(entry.getKey(), List.copyOf(list));
            }
        }
        return Map.copyOf(trimmed);
    }

    @Override
    @Transactional(readOnly = true)
    public UsMarketSessionStatusDto getUsMarketSessionStatus(Instant atUtc) {
        Instant target = atUtc != null ? atUtc : Instant.now(clock);
        Map<LocalDate, UsMarketHoliday> holidays = support.loadHolidayMap();
        SessionEvaluation eval = marketCalendar.evaluate(target, holidays);
        return new UsMarketSessionStatusDto(
            eval.tradingDay(),
            eval.sessionState().name(),
            eval.holidayName(),
            eval.currentOrLastTradingDate(),
            eval.previousCompletedTradingDate(),
            eval.nextTradingDate(),
            eval.currentSessionOpenUtc(),
            eval.currentSessionCloseUtc(),
            eval.nextRegularOpenUtc(),
            eval.nextRegularCloseUtc()
        );
    }

    private StockDailyOhlcvDto toPublicOhlcv(StockOhlcvDailyEntity e) {
        return new StockDailyOhlcvDto(
            e.getId().getTicker(),
            e.getTradeDate(),
            e.getOpenPrice(),
            e.getHighPrice(),
            e.getLowPrice(),
            e.getClosePrice(),
            e.getAdjustedClose(),
            e.getVolume()
        );
    }
}
