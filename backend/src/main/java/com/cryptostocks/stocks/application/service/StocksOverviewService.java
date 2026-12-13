package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.port.FxRatePort;
import com.cryptostocks.shared.port.FxRatePort.FxRateSnapshot;
import com.cryptostocks.stocks.adapter.out.persistence.DividendEntity;
import com.cryptostocks.stocks.adapter.out.persistence.DividendRepository;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeEntity;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeRepository;
import com.cryptostocks.stocks.adapter.out.persistence.InstitutionalFundRepository;
import com.cryptostocks.stocks.adapter.out.persistence.IpoEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.MacroIndexEntity;
import com.cryptostocks.stocks.adapter.out.persistence.MacroIndexRepository;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceEntity;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceEntity.SectorPerformanceId;
import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotRepository;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.DividendItemView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EconomicEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InstitutionalFundSummaryView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MacroIndexView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.SectorTileView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.HighlightCategory;
import com.cryptostocks.stocks.domain.model.StocksEnums.MacroIndexCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import com.cryptostocks.stocks.domain.service.SectorPerformanceAggregator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StocksOverviewService implements StocksOverviewUseCase {

    private final MacroIndexRepository macroIndexRepository;
    private final StockInstrumentRepository instrumentRepository;
    private final StockQuoteSnapshotRepository quoteRepository;
    private final SectorPerformanceRepository sectorRepository;
    private final InsiderTradeRepository insiderRepository;
    private final InstitutionalFundRepository fundRepository;
    private final StockNewsRepository newsRepository;
    private final EconomicEventRepository economicRepository;
    private final IpoEventRepository ipoRepository;
    private final DividendRepository dividendRepository;
    private final FxRatePort fxRatePort;
    private final StocksReadModelSupport support;
    private final Clock clock;

    public StocksOverviewService(
        MacroIndexRepository macroIndexRepository,
        StockInstrumentRepository instrumentRepository,
        StockQuoteSnapshotRepository quoteRepository,
        SectorPerformanceRepository sectorRepository,
        InsiderTradeRepository insiderRepository,
        InstitutionalFundRepository fundRepository,
        StockNewsRepository newsRepository,
        EconomicEventRepository economicRepository,
        IpoEventRepository ipoRepository,
        DividendRepository dividendRepository,
        FxRatePort fxRatePort,
        StocksReadModelSupport support,
        Clock clock
    ) {
        this.macroIndexRepository = macroIndexRepository;
        this.instrumentRepository = instrumentRepository;
        this.quoteRepository = quoteRepository;
        this.sectorRepository = sectorRepository;
        this.insiderRepository = insiderRepository;
        this.fundRepository = fundRepository;
        this.newsRepository = newsRepository;
        this.economicRepository = economicRepository;
        this.ipoRepository = ipoRepository;
        this.dividendRepository = dividendRepository;
        this.fxRatePort = fxRatePort;
        this.support = support;
        this.clock = clock;
    }

    @Override
    @Cacheable(cacheNames = "stocks:overview", key = "#sectorPeriod == null ? 'DAY' : #sectorPeriod.name()")
    public OverviewResult getOverview(SectorPeriod sectorPeriod) {
        SectorPeriod effectivePeriod = sectorPeriod != null ? sectorPeriod : SectorPeriod.DAY;
        List<MacroIndexView> macroIndices = loadMacroIndicesWithSharedFx();

        List<StockQuoteSnapshotEntity> topGainers = quoteRepository.findTopGainers(PageRequest.of(0, 5));
        List<StockQuoteSnapshotEntity> topLosers = quoteRepository.findTopLosers(PageRequest.of(0, 5));
        List<StockQuoteSnapshotEntity> mostActive = quoteRepository.findMostActive(PageRequest.of(0, 5));

        List<StockQuoteSnapshotEntity> shortInterestQuotes = quoteRepository.findTopShortInterest(PageRequest.of(0, 5));
        List<StockQuoteSnapshotEntity> oversold = quoteRepository.findMostOversold(PageRequest.of(0, 5));
        List<StockQuoteSnapshotEntity> overbought = quoteRepository.findMostOverbought(PageRequest.of(0, 5));

        List<InsiderTradeEntity> latestInsiders = insiderRepository.findFiltered(
            null, null, null, null, null,
            PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "transactionDate"))
        ).getContent();

        List<DividendEntity> topDividends = dividendRepository.findFiltered(
            null, null, null, null,
            PageRequest.of(0, 5, Sort.by(Sort.Order.desc("annualizedYieldPct").nullsLast()))
        ).getContent();

        List<String> neededTickers = new ArrayList<>();
        topGainers.forEach(q -> neededTickers.add(q.getTicker()));
        topLosers.forEach(q -> neededTickers.add(q.getTicker()));
        mostActive.forEach(q -> neededTickers.add(q.getTicker()));
        shortInterestQuotes.forEach(q -> neededTickers.add(q.getTicker()));
        oversold.forEach(q -> neededTickers.add(q.getTicker()));
        overbought.forEach(q -> neededTickers.add(q.getTicker()));
        latestInsiders.forEach(t -> neededTickers.add(t.getTicker()));
        topDividends.forEach(d -> neededTickers.add(d.getTicker()));

        Map<String, StockInstrumentEntity> instMap = neededTickers.isEmpty()
            ? Map.of()
            : instrumentRepository.findByTickerIn(neededTickers.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));
        Map<String, String> companyNames = support.companyNameMap(instMap.values());

        HighlightsBundle highlights = new HighlightsBundle(
            mapHighlights(topGainers, instMap),
            mapHighlights(topLosers, instMap),
            mapHighlights(mostActive, instMap)
        );

        List<SectorTileView> sectorHeatmap = sectorRepository
            .findByIdPeriodTypeOrderByReturnPctDesc(effectivePeriod)
            .stream()
            .map(this::toSectorTile)
            .toList();

        List<ShortInterestItemView> shortItems = shortInterestQuotes.stream()
            .map(q -> new ShortInterestItemView(
                q.getTicker(),
                companyNames.getOrDefault(q.getTicker(), q.getTicker()),
                q.getShortInterestPct(),
                q.getShortRatioDays()
            ))
            .toList();

        List<InsiderTradeView> insiderViews = latestInsiders.stream()
            .map(t -> support.toInsiderView(t, companyNames))
            .toList();

        List<InstitutionalFundSummaryView> fundViews = fundRepository.findFiltered(null, PageRequest.of(0, 5))
            .getContent()
            .stream()
            .map(support::toFundSummaryView)
            .toList();

        RsiExtremesView rsiExtremes = new RsiExtremesView(
            oversold.stream().map(q -> toRsiItem(q, companyNames)).toList(),
            overbought.stream().map(q -> toRsiItem(q, companyNames)).toList()
        );

        List<StockNewsView> latestNews = support.toNewsViews(
            newsRepository.findFiltered(null, null, PageRequest.of(0, 5)).getContent()
        );

        LocalDate todayBrt = LocalDate.now(clock.withZone(StocksConstants.BRT_ZONE));
        List<EconomicEventView> upcomingEvents = economicRepository
            .findInDateRange(todayBrt, todayBrt.plusDays(7))
            .stream()
            .limit(5)
            .map(support::toEconomicView)
            .toList();

        List<UsIpoItemView> upcomingIpos = ipoRepository
            .findByExpectedDateGreaterThanEqualOrderByExpectedDateAsc(todayBrt, PageRequest.of(0, 5))
            .stream()
            .map(ipo -> new UsIpoItemView(
                ipo.getTicker(),
                ipo.getCompanyName(),
                ipo.getExchange(),
                ipo.getExpectedDate(),
                ipo.getPriceRangeDisplay(),
                ipo.getStatus().name()
            ))
            .toList();

        List<DividendItemView> dividendViews = topDividends.stream()
            .map(d -> support.toDividendView(d, companyNames))
            .toList();

        Map<String, FreshnessView> allFreshness = support.loadAllFreshnessMap();
        FreshnessView overviewFreshness = allFreshness.getOrDefault(
            "OVERVIEW",
            support.loadFreshness("OVERVIEW", CadenceTier.INTRADAY_15M)
        );
        Map<String, FreshnessView> blockFreshness = new LinkedHashMap<>();
        for (String key : List.of("SHORT_INTEREST", "INSIDERS", "FUNDS", "NEWS", "ECONOMIC_CALENDAR", "IPOS", "DIVIDENDS")) {
            if (allFreshness.containsKey(key)) {
                blockFreshness.put(key, allFreshness.get(key));
            }
        }

        return new OverviewResult(
            StocksConstants.MARKET_FOCUS_LABEL_PT,
            macroIndices,
            highlights,
            sectorHeatmap,
            new OverviewSummaryBlocks(
                shortItems,
                insiderViews,
                fundViews,
                rsiExtremes,
                latestNews,
                new UsEventsAndIposView(upcomingEvents, upcomingIpos),
                dividendViews
            ),
            overviewFreshness,
            Map.copyOf(blockFreshness)
        );
    }

    @Override
    public HighlightsExpandedResult getExpandedHighlights(HighlightCategory category, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        List<StockQuoteSnapshotEntity> quotes = switch (category) {
            case GAINERS -> quoteRepository.findTopGainers(pageable);
            case LOSERS -> quoteRepository.findTopLosers(pageable);
            case MOST_ACTIVE -> quoteRepository.findMostActive(pageable);
        };
        long total = quoteRepository.count();
        int totalPages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);

        Map<String, StockInstrumentEntity> instMap = quotes.isEmpty()
            ? Map.of()
            : instrumentRepository.findByTickerIn(quotes.stream().map(StockQuoteSnapshotEntity::getTicker).toList())
                .stream()
                .collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));

        return new HighlightsExpandedResult(
            category,
            category == HighlightCategory.MOST_ACTIVE ? StocksConstants.VOLUME_DIRECTION_HINT_PT : null,
            mapHighlights(quotes, instMap),
            safePage,
            safeSize,
            total,
            totalPages,
            support.loadFreshness("OVERVIEW", CadenceTier.INTRADAY_15M)
        );
    }

    @Override
    public SectorDetailResult getSectorConstituents(SectorCode sector, SectorPeriod period) {
        SectorPeriod effectivePeriod = period != null ? period : SectorPeriod.DAY;
        List<StockInstrumentEntity> instruments = instrumentRepository.findBySectorCodeAndActiveTrueOrderByMarketCapRankAsc(sector);
        Map<String, StockQuoteSnapshotEntity> quotes = instruments.isEmpty()
            ? Map.of()
            : quoteRepository.findByTickerIn(instruments.stream().map(StockInstrumentEntity::getTicker).toList())
                .stream()
                .collect(Collectors.toMap(StockQuoteSnapshotEntity::getTicker, Function.identity()));

        List<SectorConstituentView> constituents = new ArrayList<>();
        for (StockInstrumentEntity inst : instruments) {
            StockQuoteSnapshotEntity q = quotes.get(inst.getTicker());
            if (q == null) {
                continue;
            }
            BigDecimal periodReturn = switch (effectivePeriod) {
                case DAY -> q.getDailyChangePct();
                case WEEK -> q.getChange1wPct() != null ? q.getChange1wPct() : q.getDailyChangePct();
                case MONTH -> q.getChange1mPct() != null ? q.getChange1mPct() : q.getDailyChangePct();
                case YEAR -> q.getChange12mPct() != null ? q.getChange12mPct() : q.getDailyChangePct();
            };
            constituents.add(new SectorConstituentView(
                inst.getTicker(),
                inst.getCompanyName(),
                q.getPriceUsd(),
                periodReturn,
                q.getDailyChangePct(),
                q.getMarketCapUsd()
            ));
        }
        constituents.sort(Comparator.comparing(SectorConstituentView::periodReturnPct).reversed());

        SectorTileView tile = sectorRepository.findById(new SectorPerformanceId(sector, effectivePeriod))
            .map(this::toSectorTile)
            .orElseGet(() -> new SectorTileView(
                sector,
                sector.displayNamePt(),
                effectivePeriod,
                BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN),
                constituents.size(),
                constituents.size() < SectorPerformanceAggregator.SMALL_SAMPLE_THRESHOLD,
                constituents.isEmpty() ? null : constituents.getFirst().ticker(),
                constituents.isEmpty() ? null : constituents.getLast().ticker()
            ));

        return new SectorDetailResult(
            tile,
            List.copyOf(constituents),
            support.loadFreshness("OVERVIEW", CadenceTier.INTRADAY_15M)
        );
    }

    private List<MacroIndexView> loadMacroIndicesWithSharedFx() {
        Map<MacroIndexCode, MacroIndexView> byCode = new LinkedHashMap<>();
        for (MacroIndexEntity entity : macroIndexRepository.findAllByOrderByIndexCodeAsc()) {
            byCode.put(entity.getIndexCode(), new MacroIndexView(
                entity.getIndexCode(),
                entity.getDisplayName(),
                entity.getCurrentValue(),
                entity.getDailyChangePct(),
                entity.getUnitCurrency(),
                entity.getMarketStatus(),
                entity.getReferenceAsOf()
            ));
        }
        // Always reuse shared FxRatePort for USD/BRL (zero duplicated FX calls)
        try {
            FxRateSnapshot fx = fxRatePort.getLatestRate(CurrencyCode.USD, CurrencyCode.BRL);
            if (fx != null && fx.rate() != null) {
                byCode.put(MacroIndexCode.USDBRL, new MacroIndexView(
                    MacroIndexCode.USDBRL,
                    "Dólar (USD/BRL)",
                    fx.rate(),
                    fx.dailyChangePct() != null ? fx.dailyChangePct() : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN),
                    "BRL",
                    MarketSessionState.OPEN,
                    fx.asOf()
                ));
            }
        } catch (RuntimeException ignored) {
            // Preserve persisted st_macro_index USDBRL if FxRatePort is unavailable
        }
        return List.copyOf(byCode.values());
    }

    private List<HighlightStockView> mapHighlights(
        List<StockQuoteSnapshotEntity> quotes,
        Map<String, StockInstrumentEntity> instMap
    ) {
        List<HighlightStockView> list = new ArrayList<>();
        for (StockQuoteSnapshotEntity q : quotes) {
            StockInstrumentEntity inst = instMap.get(q.getTicker());
            list.add(new HighlightStockView(
                q.getTicker(),
                inst != null ? inst.getCompanyName() : q.getTicker(),
                inst != null ? inst.getSectorNamePt() : SectorCode.INFORMATION_TECHNOLOGY.displayNamePt(),
                q.getPriceUsd(),
                q.getDailyChangePct(),
                q.getPriceDirection(),
                q.getDailyVolume(),
                q.getDollarVolumeUsd(),
                q.getMarketCapUsd(),
                q.getLiquidityTier(),
                q.isLowLiquidityWarning()
            ));
        }
        return List.copyOf(list);
    }

    private RsiSummaryItemView toRsiItem(StockQuoteSnapshotEntity q, Map<String, String> companyNames) {
        return new RsiSummaryItemView(
            q.getTicker(),
            companyNames.getOrDefault(q.getTicker(), q.getTicker()),
            q.getRsi14(),
            q.getPriceUsd(),
            q.getDailyChangePct()
        );
    }

    private SectorTileView toSectorTile(SectorPerformanceEntity e) {
        return new SectorTileView(
            e.getId().getSectorCode(),
            e.getSectorNamePt(),
            e.getId().getPeriodType(),
            e.getReturnPct(),
            e.getMonitoredStockCount(),
            e.isSmallSampleWarning(),
            e.getLeaderTicker(),
            e.getLaggardTicker()
        );
    }
}
