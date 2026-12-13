package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.EarningsEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EarningsEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeRepository;
import com.cryptostocks.stocks.adapter.out.persistence.QualitativeContextEntity;
import com.cryptostocks.stocks.adapter.out.persistence.QualitativeContextRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvBatchWriter;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotRepository;
import com.cryptostocks.stocks.api.StocksQuotePort;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EarningsEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.OhlcvPointView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort.QualitativeSynthesisResult;
import com.cryptostocks.stocks.domain.model.ComparisonSet;
import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.ChartRange;
import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Handles Ticker Search, Ticker Detail (Top 200 + cold on-demand lookup + qualitative AI outside @Transactional),
 * and Side-by-Side Comparison (1..3 distinct US tickers with BigDecimal normalized % returns).
 */
@Service
public class StockDetailOnDemandService implements StocksTickerUseCase {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int FULL_FIVE_YEARS_DAYS = 1800;
    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MM/yyyy");

    private final StockInstrumentRepository instrumentRepository;
    private final StockQuoteSnapshotRepository quoteRepository;
    private final StockOhlcvDailyRepository ohlcvRepository;
    private final StockOhlcvBatchWriter ohlcvBatchWriter;
    private final QualitativeContextRepository qualitativeRepository;
    private final EarningsEventRepository earningsRepository;
    private final InsiderTradeRepository insiderRepository;
    private final StockNewsRepository newsRepository;
    private final StocksQuotePort stocksQuotePort;
    private final StocksExternalMarketGatewayPort marketGateway;
    private final StocksNarrativeAiPort narrativeAiPort;
    private final TextSanitizerPort textSanitizer;
    private final StocksReadModelSupport support;
    private final TransactionOperations transactionOperations;
    private final Clock clock;

    public StockDetailOnDemandService(
        StockInstrumentRepository instrumentRepository,
        StockQuoteSnapshotRepository quoteRepository,
        StockOhlcvDailyRepository ohlcvRepository,
        StockOhlcvBatchWriter ohlcvBatchWriter,
        QualitativeContextRepository qualitativeRepository,
        EarningsEventRepository earningsRepository,
        InsiderTradeRepository insiderRepository,
        StockNewsRepository newsRepository,
        StocksQuotePort stocksQuotePort,
        StocksExternalMarketGatewayPort marketGateway,
        StocksNarrativeAiPort narrativeAiPort,
        TextSanitizerPort textSanitizer,
        StocksReadModelSupport support,
        TransactionOperations transactionOperations,
        Clock clock
    ) {
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.ohlcvBatchWriter = ohlcvBatchWriter;
        this.qualitativeRepository = qualitativeRepository;
        this.earningsRepository = earningsRepository;
        this.insiderRepository = insiderRepository;
        this.newsRepository = newsRepository;
        this.stocksQuotePort = stocksQuotePort;
        this.marketGateway = marketGateway;
        this.narrativeAiPort = narrativeAiPort;
        this.textSanitizer = textSanitizer;
        this.support = support;
        this.transactionOperations = transactionOperations;
        this.clock = clock;
    }

    @Override
    public TickerSearchResult searchTickers(String query, boolean includeOnDemand, int limit) {
        String clean = textSanitizer.toStrictPlainText(query == null ? "" : query, 60);
        if (clean.isBlank()) {
            throw StocksDomainException.validationError("Informe ao menos 1 caractere para buscar ações americanas.");
        }
        int clamped = Math.max(1, Math.min(25, limit));

        List<TickerSearchItemView> localItems = transactionOperations.execute(_ -> {
            List<StockInstrumentEntity> found = instrumentRepository.searchByTickerOrName(clean, PageRequest.of(0, clamped));
            Map<String, StockQuoteSnapshotEntity> quotes = quoteRepository.findByTickerIn(
                found.stream().map(StockInstrumentEntity::getTicker).toList()
            ).stream().collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));
            return found.stream()
                .map(i -> new TickerSearchItemView(
                    i.getTicker(),
                    i.getCompanyName(),
                    i.getExchange(),
                    i.getSectorNamePt(),
                    quotes.containsKey(i.getTicker()) ? quotes.get(i.getTicker()).getPriceUsd() : null,
                    i.isTop200()
                ))
                .toList();
        });

        boolean queriedExternal = false;
        String candidateTicker = clean.trim().toUpperCase(Locale.ROOT);
        if (includeOnDemand
            && (localItems == null || localItems.stream().noneMatch(i -> i.ticker().equals(candidateTicker)))
            && StocksConstants.TICKER_PATTERN.matcher(candidateTicker).matches()) {
            queriedExternal = true;
            Optional<com.cryptostocks.stocks.api.StockSpotQuoteDto> fetched = stocksQuotePort.getOrFetchQuoteOnDemand(candidateTicker);
            if (fetched.isPresent()) {
                var dto = fetched.get();
                List<TickerSearchItemView> merged = new ArrayList<>();
                merged.add(new TickerSearchItemView(
                    dto.ticker(),
                    dto.companyName(),
                    "NASDAQ",
                    dto.sectorCode(),
                    dto.priceUsd(),
                    false
                ));
                if (localItems != null) {
                    merged.addAll(localItems);
                }
                return new TickerSearchResult(List.copyOf(merged.subList(0, Math.min(clamped, merged.size()))), true);
            }
        }
        return new TickerSearchResult(localItems == null ? List.of() : localItems, queriedExternal);
    }

    @Override
    public boolean isTickerCachedLocally(String ticker) {
        if (ticker == null || ticker.isBlank()) {
            return false;
        }
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        return Boolean.TRUE.equals(transactionOperations.execute(_ ->
            instrumentRepository.existsById(normalized) && quoteRepository.existsById(normalized)
        ));
    }

    @Override
    public TickerDetailResult getTickerDetail(String rawTicker, ChartRange chartRange) {
        String ticker = normalizeAndValidateTicker(rawTicker);
        ChartRange effectiveRange = chartRange != null ? chartRange : ChartRange.FIVE_YEARS;

        // 1. Check local snapshot; if cold miss, fetch outside transaction
        boolean existsLocally = isTickerCachedLocally(ticker);
        if (!existsLocally) {
            Optional<com.cryptostocks.stocks.api.StockSpotQuoteDto> fetched = stocksQuotePort.getOrFetchQuoteOnDemand(ticker);
            if (fetched.isEmpty()) {
                throw StocksDomainException.notFound("Ação americana " + ticker + " não encontrada nas fontes públicas.");
            }
            List<StockOhlcvBar> bars = marketGateway.fetchDailyOhlcv5Y(ticker);
            if (!bars.isEmpty()) {
                transactionOperations.executeWithoutResult(_ -> ohlcvBatchWriter.upsertAll(bars));
            }
        }

        // 2. Read local snapshot and check 24h qualitative cache inside read transaction
        Instant now = Instant.now(clock);
        LocalDate todayNy = now.atZone(StocksConstants.NY_ZONE).toLocalDate();

        LocalDetailSnapshot localSnap = transactionOperations.execute(_ -> loadLocalDetailSnapshot(ticker, todayNy));
        if (localSnap == null) {
            throw StocksDomainException.notFound("Dados de cotação para " + ticker + " não encontrados.");
        }

        // 3. Qualitative synthesis strictly OUTSIDE @Transactional if cache miss or stale fingerprint
        String fingerprint = computeFingerprint(localSnap.quote());
        QualitativeContextView qualitativeView;
        if (localSnap.cachedQualitative() != null
            && fingerprint.equals(localSnap.cachedQualitative().getDataFingerprint())
            && localSnap.cachedQualitative().getExpiresAt().isAfter(now)) {
            QualitativeContextEntity cached = localSnap.cachedQualitative();
            qualitativeView = new QualitativeContextView(
                List.copyOf(cached.getFavorPoints()),
                List.copyOf(cached.getAttentionPoints()),
                List.copyOf(cached.getRiskPoints()),
                cached.getGenerationSource(),
                cached.getGeneratedAt(),
                cached.getNonAdvisoryDisclaimer()
            );
        } else {
            QualitativeSynthesisResult generated = narrativeAiPort.synthesizeQualitative(
                localSnap.instrument(),
                localSnap.quote()
            );
            qualitativeView = new QualitativeContextView(
                generated.favorPoints(),
                generated.attentionPoints(),
                generated.riskPoints(),
                generated.generationSource(),
                now,
                generated.nonAdvisoryDisclaimer()
            );
            QualitativeContextEntity toSave = new QualitativeContextEntity(
                localSnap.cachedQualitative() != null ? localSnap.cachedQualitative().getId() : UUID.randomUUID(),
                ticker,
                todayNy,
                fingerprint,
                generated.favorPoints(),
                generated.attentionPoints(),
                generated.riskPoints(),
                generated.generationSource(),
                generated.nonAdvisoryDisclaimer(),
                now,
                now.plus(Duration.ofHours(24))
            );
            transactionOperations.executeWithoutResult(_ -> qualitativeRepository.save(toSave));
        }

        // 4. Filter chart series to requested range & assemble 5Y overview
        LocalDate cutoff = todayNy.minusDays(effectiveRange.calendarDays());
        List<OhlcvPointView> allPoints = localSnap.fiveYearPoints();
        List<OhlcvPointView> chartPoints = allPoints.stream()
            .filter(p -> !p.tradeDate().isBefore(cutoff))
            .toList();

        FiveYearOverviewView fiveYearOverview = buildFiveYearOverview(allPoints, localSnap.instrument().ipoDate());

        return new TickerDetailResult(
            localSnap.instrumentSummary(),
            localSnap.metrics(),
            chartPoints,
            qualitativeView,
            localSnap.earningsHistory(),
            localSnap.nextEarnings(),
            localSnap.insiders(),
            localSnap.news(),
            fiveYearOverview,
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT,
            localSnap.freshness(),
            localSnap.sectionFreshness()
        );
    }

    @Override
    public CompareStocksResult compareStocks(List<String> rawTickers, ChartRange range) {
        ComparisonSet set = ComparisonSet.of(rawTickers);
        ChartRange effectiveRange = range != null ? range : ChartRange.ONE_YEAR;

        // Ensure all tickers exist (cold lookup outside tx if needed)
        for (String ticker : set.tickers()) {
            if (!isTickerCachedLocally(ticker)) {
                Optional<com.cryptostocks.stocks.api.StockSpotQuoteDto> fetched = stocksQuotePort.getOrFetchQuoteOnDemand(ticker);
                if (fetched.isEmpty()) {
                    throw StocksDomainException.notFound("Ação " + ticker + " não encontrada para comparação.");
                }
                List<StockOhlcvBar> bars = marketGateway.fetchDailyOhlcv5Y(ticker);
                if (!bars.isEmpty()) {
                    transactionOperations.executeWithoutResult(_ -> ohlcvBatchWriter.upsertAll(bars));
                }
            }
        }

        return transactionOperations.execute(_ -> {
            LocalDate today = LocalDate.now(clock.withZone(StocksConstants.NY_ZONE));
            LocalDate fromDate = today.minusDays(effectiveRange.calendarDays());

            Map<String, StockInstrumentEntity> instMap = instrumentRepository.findByTickerIn(set.tickers()).stream()
                .collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));
            Map<String, StockQuoteSnapshotEntity> quoteMap = quoteRepository.findByTickerIn(set.tickers()).stream()
                .collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));

            List<MarketStockRowView> sideBySide = new ArrayList<>();
            Map<String, Map<LocalDate, StockOhlcvDailyEntity>> barsByTicker = new LinkedHashMap<>();
            LocalDate commonStartDate = null;

            for (String ticker : set.tickers()) {
                StockInstrumentEntity inst = instMap.get(ticker);
                StockQuoteSnapshotEntity quote = quoteMap.get(ticker);
                if (inst == null || quote == null) {
                    throw StocksDomainException.notFound("Dados de cotação indisponíveis para " + ticker + ".");
                }
                sideBySide.add(support.toMarketRow(inst, quote));
                List<StockOhlcvDailyEntity> bars = ohlcvRepository.findByTickerAndDateRange(ticker, fromDate, today);
                Map<LocalDate, StockOhlcvDailyEntity> byDate = new LinkedHashMap<>();
                for (StockOhlcvDailyEntity bar : bars) {
                    byDate.put(bar.getTradeDate(), bar);
                }
                barsByTicker.put(ticker, byDate);
                if (!bars.isEmpty()) {
                    LocalDate first = bars.getFirst().getTradeDate();
                    if (commonStartDate == null || first.isAfter(commonStartDate)) {
                        commonStartDate = first;
                    }
                }
            }

            List<NormalizedSeriesView> normalizedSeries = new ArrayList<>();
            for (String ticker : set.tickers()) {
                StockInstrumentEntity inst = instMap.get(ticker);
                Map<LocalDate, StockOhlcvDailyEntity> byDate = barsByTicker.get(ticker);
                LocalDate startFilter = commonStartDate;
                List<StockOhlcvDailyEntity> aligned = byDate.values().stream()
                    .filter(b -> startFilter == null || !b.getTradeDate().isBefore(startFilter))
                    .sorted(Comparator.comparing(StockOhlcvDailyEntity::getTradeDate))
                    .toList();

                List<NormalizedPointView> points = new ArrayList<>();
                if (!aligned.isEmpty()) {
                    BigDecimal base = aligned.getFirst().getAdjustedClose();
                    for (StockOhlcvDailyEntity bar : aligned) {
                        BigDecimal normPct = base.compareTo(BigDecimal.ZERO) > 0
                            ? bar.getAdjustedClose().subtract(base)
                                .divide(base, StocksConstants.DECIMAL_MC)
                                .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
                                .setScale(4, RoundingMode.HALF_EVEN)
                            : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
                        points.add(new NormalizedPointView(bar.getTradeDate(), normPct, bar.getClosePrice()));
                    }
                }
                normalizedSeries.add(new NormalizedSeriesView(ticker, inst.getCompanyName(), List.copyOf(points)));
            }

            return new CompareStocksResult(
                ComparisonSet.MAX_ALLOWED_TICKERS,
                effectiveRange,
                List.copyOf(normalizedSeries),
                List.copyOf(sideBySide),
                support.loadFreshness("COMPARE", CadenceTier.INTRADAY_15M)
            );
        });
    }

    private LocalDetailSnapshot loadLocalDetailSnapshot(String ticker, LocalDate todayNy) {
        StockInstrumentEntity inst = instrumentRepository.findById(ticker).orElse(null);
        StockQuoteSnapshotEntity quote = quoteRepository.findById(ticker).orElse(null);
        if (inst == null || quote == null) {
            return null;
        }
        Map<String, String> nameMap = Map.of(ticker, inst.getCompanyName());
        List<OhlcvPointView> fiveYearPoints = ohlcvRepository
            .findByTickerAndDateRange(ticker, todayNy.minusYears(5), todayNy)
            .stream()
            .map(support::toOhlcvPoint)
            .toList();

        List<EarningsEventEntity> allEarnings = earningsRepository.findByTickerOrderByReportDateDesc(ticker);
        List<EarningsEventView> history = allEarnings.stream()
            .filter(e -> e.getStatus() == EarningsStatus.REPORTED)
            .map(e -> support.toEarningsView(e, nameMap))
            .toList();
        EarningsEventView nextEarnings = allEarnings.stream()
            .filter(e -> e.getStatus() == EarningsStatus.SCHEDULED)
            .min(Comparator.comparing(EarningsEventEntity::getReportDate))
            .map(e -> support.toEarningsView(e, nameMap))
            .orElse(null);

        List<InsiderTradeView> insiders = insiderRepository.findTop10ByTickerOrderByTransactionDateDesc(ticker).stream()
            .map(t -> support.toInsiderView(t, nameMap))
            .toList();

        List<StockNewsView> news = support.toNewsViews(
            newsRepository.findFiltered(ticker, null, PageRequest.of(0, 10)).getContent()
        );

        QualitativeContextEntity cachedQual = qualitativeRepository.findByTickerAndSnapshotDate(ticker, todayNy).orElse(null);

        Map<String, FreshnessView> allFreshness = support.loadAllFreshnessMap();
        FreshnessView detailFreshness = allFreshness.getOrDefault(
            "TICKER_DETAIL",
            support.loadFreshness("TICKER_DETAIL", CadenceTier.INTRADAY_15M)
        );
        Map<String, FreshnessView> sectionFreshness = new LinkedHashMap<>();
        for (String key : List.of("EARNINGS", "INSIDERS", "NEWS", "SHORT_INTEREST")) {
            if (allFreshness.containsKey(key)) {
                sectionFreshness.put(key, allFreshness.get(key));
            }
        }

        InstrumentSummaryView instSummary = new InstrumentSummaryView(
            inst.getTicker(),
            inst.getCompanyName(),
            inst.getExchange(),
            inst.getSectorCode(),
            inst.getSectorNamePt(),
            inst.getIndustryName(),
            inst.getIpoDate(),
            inst.isTop200()
        );
        TickerDetailMetricsView metrics = new TickerDetailMetricsView(
            support.toMarketRow(inst, quote),
            quote.getHigh52wUsd(),
            quote.getLow52wUsd(),
            quote.getShortInterestPct(),
            quote.getShortRatioDays(),
            quote.getDividendYieldPct(),
            quote.getQuoteAsOf(),
            quote.getFundamentalsAsOf(),
            quote.getShortInterestAsOf()
        );

        return new LocalDetailSnapshot(
            support.toDomainInstrument(inst),
            support.toDomainQuote(quote),
            instSummary,
            metrics,
            fiveYearPoints,
            history,
            nextEarnings,
            insiders,
            news,
            cachedQual,
            detailFreshness,
            Map.copyOf(sectionFreshness)
        );
    }

    private FiveYearOverviewView buildFiveYearOverview(List<OhlcvPointView> points, LocalDate ipoDate) {
        if (points == null || points.isEmpty()) {
            return new FiveYearOverviewView(false, 0, ipoDate, "Histórico diário ainda não disponível para esta ação.", null, null, null, List.of());
        }
        LocalDate firstDate = points.getFirst().tradeDate();
        LocalDate lastDate = points.getLast().tradeDate();
        int spanDays = (int) Math.max(0L, ChronoUnit.DAYS.between(firstDate, lastDate));
        boolean hasFullFive = spanDays >= FULL_FIVE_YEARS_DAYS;
        String notice = hasFullFive
            ? null
            : "Histórico disponível desde " + firstDate.format(MONTH_YEAR) + " (empresa listada há menos de 5 anos).";

        BigDecimal firstAdj = points.getFirst().adjustedClose();
        BigDecimal lastAdj = points.getLast().adjustedClose();
        BigDecimal totalReturn = firstAdj.compareTo(BigDecimal.ZERO) > 0
            ? lastAdj.subtract(firstAdj).divide(firstAdj, StocksConstants.DECIMAL_MC).multiply(HUNDRED, StocksConstants.DECIMAL_MC).setScale(4, RoundingMode.HALF_EVEN)
            : null;
        BigDecimal high5y = points.stream().map(OhlcvPointView::high).max(Comparator.naturalOrder()).orElse(null);
        BigDecimal low5y = points.stream().map(OhlcvPointView::low).min(Comparator.naturalOrder()).orElse(null);

        return new FiveYearOverviewView(
            hasFullFive,
            spanDays,
            firstDate,
            notice,
            totalReturn,
            high5y,
            low5y,
            points
        );
    }

    private String normalizeAndValidateTicker(String raw) {
        if (raw == null || raw.isBlank()) {
            throw StocksDomainException.validationError("Ticker é obrigatório.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!StocksConstants.TICKER_PATTERN.matcher(normalized).matches()) {
            throw StocksDomainException.validationError("Formato de ticker inválido: " + normalized);
        }
        return normalized;
    }

    private String computeFingerprint(StockQuoteSnapshot q) {
        String raw = String.join("|",
            q.ticker(),
            q.priceUsd().toPlainString(),
            q.dailyChangePct().toPlainString(),
            String.valueOf(q.peRatio()),
            String.valueOf(q.roePct()),
            String.valueOf(q.rsi14()),
            String.valueOf(q.distanceFromHighPct()),
            String.valueOf(q.shortInterestPct())
        );
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private record LocalDetailSnapshot(
        StockInstrument instrument,
        StockQuoteSnapshot quote,
        InstrumentSummaryView instrumentSummary,
        TickerDetailMetricsView metrics,
        List<OhlcvPointView> fiveYearPoints,
        List<EarningsEventView> earningsHistory,
        EarningsEventView nextEarnings,
        List<InsiderTradeView> insiders,
        List<StockNewsView> news,
        QualitativeContextEntity cachedQualitative,
        FreshnessView freshness,
        Map<String, FreshnessView> sectionFreshness
    ) {
    }
}
