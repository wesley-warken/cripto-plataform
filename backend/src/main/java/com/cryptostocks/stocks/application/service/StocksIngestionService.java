package com.cryptostocks.stocks.application.service;

import com.cryptostocks.stocks.adapter.out.persistence.AccelerationCardEntity;
import com.cryptostocks.stocks.adapter.out.persistence.AccelerationCardRepository;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportEntity;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportEntity.MacroIndicatorJson;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportEntity.StockHighlightJson;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportRepository;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.MacroIndexEntity;
import com.cryptostocks.stocks.adapter.out.persistence.MacroIndexRepository;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceEntity;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceEntity.SectorPerformanceId;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvBatchWriter;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotRepository;
import com.cryptostocks.stocks.adapter.out.persistence.SubviewFreshnessEntity;
import com.cryptostocks.stocks.adapter.out.persistence.SubviewFreshnessRepository;
import com.cryptostocks.stocks.api.UsStocksDailyOhlcvClosedEvent;
import com.cryptostocks.stocks.api.UsStocksDailyReportPublishedEvent;
import com.cryptostocks.stocks.api.UsStocksQuotesRefreshedEvent;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalEconomicEventRecord;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalQuoteRecord;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.FailoverResult;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort.AccelerationNarrativeResult;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort.ReportNarrativeResult;
import com.cryptostocks.stocks.application.port.out.TechnicalIndicatorCalculatorPort;
import com.cryptostocks.stocks.application.port.out.TechnicalIndicatorCalculatorPort.TechnicalSnapshot;
import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.EconomicEventStatus;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import com.cryptostocks.stocks.domain.service.AccelerationScoringService;
import com.cryptostocks.stocks.domain.service.AccelerationScoringService.AccelerationInput;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.MacroSummaryFact;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.StockHighlightFact;
import com.cryptostocks.stocks.domain.service.FundamentalMetricEvaluator;
import com.cryptostocks.stocks.domain.service.LiquidityClassifier;
import com.cryptostocks.stocks.domain.service.SectorPerformanceAggregator;
import com.cryptostocks.stocks.domain.service.SectorPerformanceAggregator.SectorAggregate;
import com.cryptostocks.stocks.domain.service.SectorPerformanceAggregator.StockReturnInput;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar.SessionEvaluation;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Orchestrates scheduled & failover-safe ingestion cycles for Stocks Intelligence (004).
 * Strictly executes ALL outbound HTTP and AI synthesis OUTSIDE @Transactional boundaries,
 * using short TransactionOperations blocks solely for DB persistence + Modulith event outbox.
 */
@Service
public class StocksIngestionService {

    private final StockInstrumentRepository instrumentRepository;
    private final StockQuoteSnapshotRepository quoteRepository;
    private final StockOhlcvDailyRepository ohlcvRepository;
    private final StockOhlcvBatchWriter ohlcvBatchWriter;
    private final MacroIndexRepository macroIndexRepository;
    private final SectorPerformanceRepository sectorRepository;
    private final EconomicEventRepository economicRepository;
    private final AccelerationCardRepository accelerationRepository;
    private final DailyReportRepository reportRepository;
    private final SubviewFreshnessRepository freshnessRepository;
    private final StocksExternalMarketGatewayPort marketGateway;
    private final TechnicalIndicatorCalculatorPort indicatorCalculator;
    private final StocksNarrativeAiPort narrativeAiPort;
    private final UsMarketCalendar marketCalendar;
    private final LiquidityClassifier liquidityClassifier;
    private final FundamentalMetricEvaluator metricEvaluator;
    private final SectorPerformanceAggregator sectorAggregator;
    private final AccelerationScoringService accelerationScoring;
    private final StocksReadModelSupport support;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;
    private final Clock clock;

    public StocksIngestionService(
        StockInstrumentRepository instrumentRepository,
        StockQuoteSnapshotRepository quoteRepository,
        StockOhlcvDailyRepository ohlcvRepository,
        StockOhlcvBatchWriter ohlcvBatchWriter,
        MacroIndexRepository macroIndexRepository,
        SectorPerformanceRepository sectorRepository,
        EconomicEventRepository economicRepository,
        AccelerationCardRepository accelerationRepository,
        DailyReportRepository reportRepository,
        SubviewFreshnessRepository freshnessRepository,
        StocksExternalMarketGatewayPort marketGateway,
        TechnicalIndicatorCalculatorPort indicatorCalculator,
        StocksNarrativeAiPort narrativeAiPort,
        UsMarketCalendar marketCalendar,
        LiquidityClassifier liquidityClassifier,
        FundamentalMetricEvaluator metricEvaluator,
        SectorPerformanceAggregator sectorAggregator,
        AccelerationScoringService accelerationScoring,
        StocksReadModelSupport support,
        ApplicationEventPublisher eventPublisher,
        TransactionOperations transactionOperations,
        Clock clock
    ) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.ohlcvBatchWriter = ohlcvBatchWriter;
        this.macroIndexRepository = macroIndexRepository;
        this.sectorRepository = sectorRepository;
        this.economicRepository = economicRepository;
        this.accelerationRepository = accelerationRepository;
        this.reportRepository = reportRepository;
        this.freshnessRepository = freshnessRepository;
        this.marketGateway = marketGateway;
        this.indicatorCalculator = indicatorCalculator;
        this.narrativeAiPort = narrativeAiPort;
        this.marketCalendar = marketCalendar;
        this.liquidityClassifier = liquidityClassifier;
        this.metricEvaluator = metricEvaluator;
        this.sectorAggregator = sectorAggregator;
        this.accelerationScoring = accelerationScoring;
        this.support = support;
        this.eventPublisher = eventPublisher;
        this.transactionOperations = transactionOperations;
        this.clock = clock;
    }

    /**
     * 15-minute intraday quote refresh cycle with automated 403/429 failover + isolated freshness update.
     */
    public void refreshIntradayQuotesCycle() {
        Instant now = Instant.now(clock);
        Map<LocalDate, UsMarketHoliday> holidays = transactionOperations.execute(_ -> support.loadHolidayMap());
        SessionEvaluation session = marketCalendar.evaluate(now, holidays != null ? holidays : Map.of());

        List<StockInstrumentEntity> top200 = transactionOperations.execute(
            _ -> instrumentRepository.findByTop200TrueAndActiveTrueOrderByMarketCapRankAsc()
        );
        if (top200 == null || top200.isEmpty()) {
            return;
        }
        List<String> tickers = top200.stream().map(StockInstrumentEntity::getTicker).toList();

        // Outbound HTTP strictly OUTSIDE transaction
        FailoverResult<List<ExternalQuoteRecord>> result = marketGateway.fetchBatchQuotes(tickers);

        transactionOperations.executeWithoutResult(_ -> {
            int updatedCount = 0;
            if (!result.payload().isEmpty()) {
                Map<String, StockQuoteSnapshotEntity> existing = quoteRepository.findByTickerIn(tickers).stream()
                    .collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));
                for (ExternalQuoteRecord rec : result.payload()) {
                    StockQuoteSnapshotEntity prev = existing.get(rec.ticker());
                    BigDecimal dollarVol = rec.priceUsd().multiply(rec.dailyVolume());
                    StockQuoteSnapshotEntity next = new StockQuoteSnapshotEntity(
                        rec.ticker(),
                        rec.priceUsd(),
                        rec.previousCloseUsd(),
                        rec.dailyChangePct(),
                        liquidityClassifier.classifyDirection(rec.dailyChangePct()),
                        rec.dailyVolume(),
                        rec.avgVolume30d() != null ? rec.avgVolume30d() : (prev != null ? prev.getAvgVolume30d() : null),
                        dollarVol,
                        rec.marketCapUsd() != null ? rec.marketCapUsd() : (prev != null ? prev.getMarketCapUsd() : null),
                        liquidityClassifier.classifyTier(rec.marketCapUsd() != null ? rec.marketCapUsd() : (prev != null ? prev.getMarketCapUsd() : null)),
                        liquidityClassifier.isLowLiquidityWarning(rec.marketCapUsd(), dollarVol),
                        prev != null ? prev.getChange1hPct() : null,
                        prev != null ? prev.getChange1wPct() : null,
                        prev != null ? prev.getChange1mPct() : null,
                        prev != null ? prev.getChange12mPct() : null,
                        rec.peRatio() != null ? rec.peRatio() : (prev != null ? prev.getPeRatio() : null),
                        prev != null ? prev.getRoePct() : null,
                        rec.high52wUsd() != null ? rec.high52wUsd() : (prev != null ? prev.getHigh52wUsd() : null),
                        rec.low52wUsd() != null ? rec.low52wUsd() : (prev != null ? prev.getLow52wUsd() : null),
                        metricEvaluator.computeOscillation1yPct(
                            rec.high52wUsd() != null ? rec.high52wUsd() : (prev != null ? prev.getHigh52wUsd() : null),
                            rec.low52wUsd() != null ? rec.low52wUsd() : (prev != null ? prev.getLow52wUsd() : null)
                        ),
                        metricEvaluator.computeDistanceFromHighPct(
                            rec.priceUsd(),
                            rec.high52wUsd() != null ? rec.high52wUsd() : (prev != null ? prev.getHigh52wUsd() : null)
                        ),
                        prev != null ? prev.getRsi14() : null,
                        prev != null ? prev.getSma20Usd() : null,
                        prev != null ? prev.getSma50Usd() : null,
                        prev != null ? prev.getDaysToNextEarnings() : null,
                        prev != null ? prev.getNextEarningsDate() : null,
                        prev != null ? prev.getShortInterestPct() : null,
                        prev != null ? prev.getShortRatioDays() : null,
                        rec.dividendYieldPct() != null ? rec.dividendYieldPct() : (prev != null ? prev.getDividendYieldPct() : null),
                        session.sessionState(),
                        rec.quoteAsOf(),
                        prev != null ? prev.getFundamentalsAsOf() : null,
                        prev != null ? prev.getShortInterestAsOf() : null
                    );
                    quoteRepository.save(next);
                    updatedCount++;
                }
                recomputeSectorAggregates(top200, now);
            }

            Instant validTs = result.status() == FreshnessStatus.DEGRADED ? null : now;
            updateSubviewFreshness("OVERVIEW", CadenceTier.INTRADAY_15M, result.status(), validTs, now, result.activeProvider(), result.userNoticePtBr());
            updateSubviewFreshness("MARKET", CadenceTier.INTRADAY_15M, result.status(), validTs, now, result.activeProvider(), result.userNoticePtBr());
            updateSubviewFreshness("TICKER_DETAIL", CadenceTier.INTRADAY_15M, result.status(), validTs, now, result.activeProvider(), result.userNoticePtBr());

            eventPublisher.publishEvent(new UsStocksQuotesRefreshedEvent(
                now,
                updatedCount,
                result.degradedOrStale(),
                result.activeProvider()
            ));
        });
    }

    /**
     * Economic calendar sync cycle with Nasdaq -> FRED -> Stale-While-Revalidate failover (isolated subview).
     */
    public void refreshEconomicCalendarCycle(LocalDate targetDate) {
        Instant now = Instant.now(clock);
        FailoverResult<List<ExternalEconomicEventRecord>> result = marketGateway.fetchEconomicCalendar(targetDate);

        transactionOperations.executeWithoutResult(_ -> {
            for (ExternalEconomicEventRecord rec : result.payload()) {
                UUID id = economicRepository.findByEventKey(rec.eventKey())
                    .map(EconomicEventEntity::getId)
                    .orElseGet(UUID::randomUUID);
                economicRepository.save(new EconomicEventEntity(
                    id,
                    rec.eventKey(),
                    rec.eventName(),
                    rec.category(),
                    rec.eventDate(),
                    rec.scheduledAtUtc(),
                    rec.importanceLevel(),
                    rec.released() ? EconomicEventStatus.RELEASED : EconomicEventStatus.SCHEDULED,
                    rec.actualDisplay(),
                    null,
                    rec.forecastDisplay(),
                    rec.previousDisplay(),
                    null,
                    rec.sourceName(),
                    now
                ));
            }
            Instant validTs = result.status() == FreshnessStatus.DEGRADED ? null : now;
            updateSubviewFreshness("ECONOMIC_CALENDAR", CadenceTier.DAILY, result.status(), validTs, now, result.activeProvider(), result.userNoticePtBr());
        });
    }

    /**
     * Nightly 5Y OHLCV sync + local Ta4j DecimalNum RSI-14/SMA-20/SMA-50 + Acceleration showcase recompute.
     */
    public void refreshDailyOhlcvAndIndicatorsCycle() {
        Instant now = Instant.now(clock);
        LocalDate tradingDate = now.atZone(StocksConstants.NY_ZONE).toLocalDate();
        List<StockInstrumentEntity> top200 = transactionOperations.execute(
            _ -> instrumentRepository.findByTop200TrueAndActiveTrueOrderByMarketCapRankAsc()
        );
        if (top200 == null || top200.isEmpty()) {
            return;
        }

        int synced = 0;
        for (StockInstrumentEntity inst : top200) {
            List<StockOhlcvBar> bars = marketGateway.fetchDailyOhlcv5Y(inst.getTicker());
            if (!bars.isEmpty()) {
                TechnicalSnapshot tech = indicatorCalculator.calculate(bars);
                transactionOperations.executeWithoutResult(_ -> {
                    ohlcvBatchWriter.upsertAll(bars);
                    quoteRepository.findById(inst.getTicker()).ifPresent(q -> {
                        StockQuoteSnapshotEntity updated = new StockQuoteSnapshotEntity(
                            q.getTicker(), q.getPriceUsd(), q.getPreviousCloseUsd(), q.getDailyChangePct(),
                            q.getPriceDirection(), q.getDailyVolume(), q.getAvgVolume30d(), q.getDollarVolumeUsd(),
                            q.getMarketCapUsd(), q.getLiquidityTier(), q.isLowLiquidityWarning(),
                            q.getChange1hPct(), q.getChange1wPct(), q.getChange1mPct(), q.getChange12mPct(),
                            q.getPeRatio(), q.getRoePct(), q.getHigh52wUsd(), q.getLow52wUsd(),
                            q.getOscillation1yPct(), q.getDistanceFromHighPct(),
                            tech.rsi14(), tech.sma20Usd(), tech.sma50Usd(),
                            q.getDaysToNextEarnings(), q.getNextEarningsDate(),
                            q.getShortInterestPct(), q.getShortRatioDays(), q.getDividendYieldPct(),
                            q.getMarketStatus(), q.getQuoteAsOf(), now, q.getShortInterestAsOf()
                        );
                        quoteRepository.save(updated);
                    });
                });
                synced++;
            }
        }

        recomputeAccelerationCards(tradingDate, top200, now);

        int finalSynced = synced;
        transactionOperations.executeWithoutResult(_ ->
            eventPublisher.publishEvent(new UsStocksDailyOhlcvClosedEvent(tradingDate, finalSynced, Instant.now(clock)))
        );
    }

    /**
     * Generates a weekday-only Daily Report (PRE_MARKET / MARKET_CLOSE) strictly guarded by UsMarketCalendar.
     * Produces ZERO empty reports on weekends or official NYSE/Nasdaq holidays (SC-009).
     */
    public Optional<UUID> generateDailyReportIfTradingDay(ReportEditionType editionType) {
        Instant now = Instant.now(clock);
        LocalDate todayNy = now.atZone(StocksConstants.NY_ZONE).toLocalDate();
        Map<LocalDate, UsMarketHoliday> holidays = transactionOperations.execute(_ -> support.loadHolidayMap());
        if (!marketCalendar.isTradingDay(todayNy, holidays != null ? holidays : Map.of())) {
            return Optional.empty();
        }

        boolean alreadyExists = Boolean.TRUE.equals(transactionOperations.execute(
            _ -> reportRepository.findByTradingDateAndEditionType(todayNy, editionType).isPresent()
        ));
        if (alreadyExists) {
            return Optional.empty();
        }

        List<MacroIndexEntity> macros = transactionOperations.execute(_ -> macroIndexRepository.findAllByOrderByIndexCodeAsc());
        List<StockQuoteSnapshotEntity> topMovers = transactionOperations.execute(_ -> quoteRepository.findTopGainers(PageRequest.of(0, 6)));
        Map<String, StockInstrumentEntity> instMap = transactionOperations.execute(_ -> {
            if (topMovers == null || topMovers.isEmpty()) return Map.<String, StockInstrumentEntity>of();
            return instrumentRepository.findByTickerIn(topMovers.stream().map(StockQuoteSnapshotEntity::getTicker).toList())
                .stream().collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));
        });

        List<MacroSummaryFact> macroFacts = (macros == null ? List.<MacroIndexEntity>of() : macros).stream()
            .map(m -> new MacroSummaryFact(m.getDisplayName(), m.getCurrentValue(), m.getDailyChangePct()))
            .toList();
        List<StockHighlightFact> moverFacts = (topMovers == null ? List.<StockQuoteSnapshotEntity>of() : topMovers).stream()
            .map(q -> {
                StockInstrumentEntity inst = instMap != null ? instMap.get(q.getTicker()) : null;
                return new StockHighlightFact(
                    q.getTicker(),
                    inst != null ? inst.getCompanyName() : q.getTicker(),
                    q.getDailyChangePct(),
                    inst != null ? inst.getSectorNamePt() : "Mercado EUA"
                );
            })
            .toList();

        // AI synthesis + deterministic fallback strictly OUTSIDE transaction
        ReportNarrativeResult draft = narrativeAiPort.synthesizeDailyReport(todayNy, editionType, macroFacts, moverFacts);

        List<MacroIndicatorJson> indicatorJson = (macros == null ? List.<MacroIndexEntity>of() : macros).stream()
            .map(m -> new MacroIndicatorJson(
                m.getIndexCode().name(),
                m.getDisplayName(),
                m.getCurrentValue().toPlainString(),
                m.getDailyChangePct().toPlainString(),
                m.getUnitCurrency(),
                m.getMarketStatus().name(),
                m.getReferenceAsOf().toString()
            ))
            .toList();
        List<StockHighlightJson> highlightJson = draft.highlights().stream()
            .map(h -> new StockHighlightJson(
                h.ticker(),
                h.companyName(),
                h.dailyChangePct().toPlainString(),
                h.contextPtBr()
            ))
            .toList();

        UUID reportId = UUID.randomUUID();
        transactionOperations.executeWithoutResult(_ -> {
            DailyReportEntity entity = new DailyReportEntity(
                reportId,
                todayNy,
                editionType,
                now,
                draft.titlePtBr(),
                draft.executiveSummaryPtBr(),
                indicatorJson,
                highlightJson,
                draft.generationSource(),
                draft.nonAdvisoryDisclaimer()
            );
            reportRepository.save(entity);
            updateSubviewFreshness("REPORTS", CadenceTier.WEEKDAY_TWICE, FreshnessStatus.FRESH, now, now, draft.generationSource().name(), null);
            eventPublisher.publishEvent(new UsStocksDailyReportPublishedEvent(
                reportId,
                todayNy,
                editionType.name(),
                draft.generationSource().name(),
                now
            ));
        });
        return Optional.of(reportId);
    }

    private void recomputeAccelerationCards(LocalDate calcDate, List<StockInstrumentEntity> top200, Instant now) {
        Map<String, StockQuoteSnapshotEntity> quotes = transactionOperations.execute(_ ->
            quoteRepository.findByTickerIn(top200.stream().map(StockInstrumentEntity::getTicker).toList())
                .stream().collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()))
        );
        if (quotes == null) {
            return;
        }
        for (StockInstrumentEntity inst : top200) {
            StockQuoteSnapshotEntity q = quotes.get(inst.getTicker());
            if (q == null) {
                continue;
            }
            Optional<AccelerationScore> optScore = accelerationScoring.evaluateForShowcase(new AccelerationInput(
                q.getPriceUsd(), q.getDailyChangePct(), q.getChange1mPct(), q.getChange12mPct(),
                q.getSma20Usd(), q.getSma50Usd(), q.getRsi14(), q.getDistanceFromHighPct(),
                q.getDailyVolume(), q.getAvgVolume30d(), null, null, q.getRoePct()
            ));
            if (optScore.isEmpty()) {
                continue;
            }
            AccelerationScore score = optScore.get();
            // AI / deterministic narrative strictly OUTSIDE transaction
            AccelerationNarrativeResult narrative = narrativeAiPort.synthesizeAcceleration(
                support.toDomainInstrument(inst), support.toDomainQuote(q), score
            );
            Map<String, Integer> compMap = new LinkedHashMap<>();
            compMap.put("momentumPts", score.breakdown().momentumPts());
            compMap.put("rsiZonePts", score.breakdown().rsiZonePts());
            compMap.put("highProximityPts", score.breakdown().highProximityPts());
            compMap.put("relativeVolumePts", score.breakdown().relativeVolumePts());
            compMap.put("catalystPts", score.breakdown().catalystPts());

            Map<String, String> keyMetrics = new LinkedHashMap<>();
            keyMetrics.put("priceUsd", q.getPriceUsd().toPlainString());
            keyMetrics.put("dailyChangePct", q.getDailyChangePct().toPlainString());
            if (q.getRsi14() != null) keyMetrics.put("rsi14", q.getRsi14().toPlainString());
            if (q.getDistanceFromHighPct() != null) keyMetrics.put("distanceFromHighPct", q.getDistanceFromHighPct().toPlainString());
            if (score.relativeVolumeRatio() != null) keyMetrics.put("relativeVolumeRatio", score.relativeVolumeRatio().toPlainString());

            transactionOperations.executeWithoutResult(_ -> {
                UUID existingId = accelerationRepository.findByTickerAndCalculationDate(inst.getTicker(), calcDate)
                    .map(AccelerationCardEntity::getId)
                    .orElseGet(UUID::randomUUID);
                accelerationRepository.save(new AccelerationCardEntity(
                    existingId,
                    inst.getTicker(),
                    calcDate,
                    (short) score.score(),
                    score.stage(),
                    score.stageColor(),
                    compMap,
                    narrative.explanationPtBr(),
                    narrative.generationSource(),
                    keyMetrics,
                    List.of(),
                    narrative.nonAdvisoryDisclaimer(),
                    now
                ));
            });
        }
    }

    private void recomputeSectorAggregates(List<StockInstrumentEntity> top200, Instant now) {
        Map<String, StockQuoteSnapshotEntity> quotes = quoteRepository.findByTickerIn(
            top200.stream().map(StockInstrumentEntity::getTicker).toList()
        ).stream().collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));

        for (SectorPeriod period : SectorPeriod.values()) {
            List<StockReturnInput> inputs = new ArrayList<>();
            for (StockInstrumentEntity inst : top200) {
                StockQuoteSnapshotEntity q = quotes.get(inst.getTicker());
                if (q == null) continue;
                BigDecimal ret = switch (period) {
                    case DAY -> q.getDailyChangePct();
                    case WEEK -> q.getChange1wPct();
                    case MONTH -> q.getChange1mPct();
                    case YEAR -> q.getChange12mPct();
                };
                if (ret != null) {
                    inputs.add(new StockReturnInput(inst.getTicker(), inst.getSectorCode(), ret));
                }
            }
            for (SectorAggregate agg : sectorAggregator.aggregate(period, inputs, now)) {
                sectorRepository.save(new SectorPerformanceEntity(
                    new SectorPerformanceId(agg.sectorCode(), agg.period()),
                    agg.sectorNamePt(),
                    agg.returnPct(),
                    agg.monitoredStockCount(),
                    agg.smallSampleWarning(),
                    agg.leaderTicker(),
                    agg.laggardTicker(),
                    agg.calculatedAsOf()
                ));
            }
        }
    }

    private void updateSubviewFreshness(
        String key,
        CadenceTier cadence,
        FreshnessStatus status,
        Instant validAsOfOrNull,
        Instant attemptAt,
        String provider,
        String noticePtBr
    ) {
        SubviewFreshnessEntity entity = freshnessRepository.findById(key).orElseGet(() ->
            new SubviewFreshnessEntity(key, cadence, status, validAsOfOrNull, attemptAt, provider, noticePtBr)
        );
        entity.updateState(status, validAsOfOrNull, attemptAt, provider, noticePtBr);
        freshnessRepository.save(entity);
    }
}
