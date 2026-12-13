package com.cryptostocks.stocks.application.service;

import com.cryptostocks.stocks.adapter.out.persistence.DividendEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EarningsEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeEntity;
import com.cryptostocks.stocks.adapter.out.persistence.InstitutionalFundEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsTickerEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsTickerRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockQuoteSnapshotEntity;
import com.cryptostocks.stocks.adapter.out.persistence.SubviewFreshnessEntity;
import com.cryptostocks.stocks.adapter.out.persistence.SubviewFreshnessRepository;
import com.cryptostocks.stocks.adapter.out.persistence.UsMarketHolidayEntity;
import com.cryptostocks.stocks.adapter.out.persistence.UsMarketHolidayRepository;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.DividendItemView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EarningsEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EconomicEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InstitutionalFundSummaryView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.OhlcvPointView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Shared mapper & telemetry lookup helper inside the stocks application layer.
 */
@Component
public class StocksReadModelSupport {

    private final SubviewFreshnessRepository freshnessRepository;
    private final UsMarketHolidayRepository holidayRepository;
    private final StockNewsTickerRepository newsTickerRepository;
    private final Clock clock;

    public StocksReadModelSupport(
        SubviewFreshnessRepository freshnessRepository,
        UsMarketHolidayRepository holidayRepository,
        StockNewsTickerRepository newsTickerRepository,
        Clock clock
    ) {
        this.freshnessRepository = freshnessRepository;
        this.holidayRepository = holidayRepository;
        this.newsTickerRepository = newsTickerRepository;
        this.clock = clock;
    }

    public Map<LocalDate, UsMarketHoliday> loadHolidayMap() {
        Map<LocalDate, UsMarketHoliday> map = new HashMap<>();
        for (UsMarketHolidayEntity entity : holidayRepository.findAll()) {
            map.put(
                entity.getHolidayDate(),
                new UsMarketHoliday(entity.getHolidayDate(), entity.getHolidayName(), entity.getClosureType())
            );
        }
        return map;
    }

    public FreshnessView loadFreshness(String subviewKey, CadenceTier defaultCadence) {
        return freshnessRepository.findById(subviewKey)
            .map(this::toFreshnessView)
            .orElseGet(() -> new FreshnessView(
                subviewKey,
                defaultCadence,
                FreshnessStatus.FRESH,
                false,
                Instant.now(clock),
                "LOCAL_CACHE",
                StocksConstants.DISPLAY_TIMEZONE,
                null
            ));
    }

    public Map<String, FreshnessView> loadAllFreshnessMap() {
        Map<String, FreshnessView> map = new LinkedHashMap<>();
        for (SubviewFreshnessEntity entity : freshnessRepository.findAllByOrderBySubviewKeyAsc()) {
            map.put(entity.getSubviewKey(), toFreshnessView(entity));
        }
        return map;
    }

    public FreshnessView toFreshnessView(SubviewFreshnessEntity e) {
        return new FreshnessView(
            e.getSubviewKey(),
            e.getCadenceTier(),
            e.getStatus(),
            e.getStatus() != FreshnessStatus.FRESH,
            e.getLastValidAsOfUtc(),
            e.getActiveProvider(),
            StocksConstants.DISPLAY_TIMEZONE,
            e.getUserNoticePtBr()
        );
    }

    public MarketStockRowView toMarketRow(StockInstrumentEntity i, StockQuoteSnapshotEntity q) {
        return new MarketStockRowView(
            i.getTicker(),
            i.getCompanyName(),
            i.getSectorCode(),
            i.getSectorNamePt(),
            q.getPriceUsd(),
            q.getDailyChangePct(),
            q.getMarketCapUsd(),
            q.getChange12mPct(),
            q.getPeRatio(),
            q.getRoePct(),
            q.getOscillation1yPct(),
            q.getRsi14(),
            q.getDistanceFromHighPct(),
            q.getDaysToNextEarnings(),
            q.getMarketStatus()
        );
    }

    public StockInstrument toDomainInstrument(StockInstrumentEntity e) {
        return new StockInstrument(
            e.getTicker(),
            e.getCompanyName(),
            e.getCik(),
            e.getExchange(),
            e.getSectorCode(),
            e.getSectorNamePt(),
            e.getIndustryName(),
            e.getIpoDate(),
            e.isTop200(),
            e.getMarketCapRank(),
            e.isActive(),
            e.getLastOnDemandRequestedAt(),
            e.getCreatedAt(),
            e.getUpdatedAt()
        );
    }

    public StockQuoteSnapshot toDomainQuote(StockQuoteSnapshotEntity e) {
        return new StockQuoteSnapshot(
            e.getTicker(),
            e.getPriceUsd(),
            e.getPreviousCloseUsd(),
            e.getDailyChangePct(),
            e.getPriceDirection(),
            e.getDailyVolume(),
            e.getAvgVolume30d(),
            e.getDollarVolumeUsd(),
            e.getMarketCapUsd(),
            e.getLiquidityTier(),
            e.isLowLiquidityWarning(),
            e.getChange1hPct(),
            e.getChange1wPct(),
            e.getChange1mPct(),
            e.getChange12mPct(),
            e.getPeRatio(),
            e.getRoePct(),
            e.getHigh52wUsd(),
            e.getLow52wUsd(),
            e.getOscillation1yPct(),
            e.getDistanceFromHighPct(),
            e.getRsi14(),
            e.getSma20Usd(),
            e.getSma50Usd(),
            e.getDaysToNextEarnings(),
            e.getNextEarningsDate(),
            e.getShortInterestPct(),
            e.getShortRatioDays(),
            e.getDividendYieldPct(),
            e.getMarketStatus(),
            e.getQuoteAsOf(),
            e.getFundamentalsAsOf(),
            e.getShortInterestAsOf()
        );
    }

    public OhlcvPointView toOhlcvPoint(StockOhlcvDailyEntity e) {
        return new OhlcvPointView(
            e.getTradeDate(),
            e.getOpenPrice(),
            e.getHighPrice(),
            e.getLowPrice(),
            e.getClosePrice(),
            e.getAdjustedClose(),
            e.getVolume()
        );
    }

    public StockOhlcvBar toDomainBar(StockOhlcvDailyEntity e) {
        return new StockOhlcvBar(
            e.getId().getTicker(),
            e.getId().getBucketTime(),
            e.getTradeDate(),
            e.getOpenPrice(),
            e.getHighPrice(),
            e.getLowPrice(),
            e.getClosePrice(),
            e.getAdjustedClose(),
            e.getVolume()
        );
    }

    public List<StockNewsView> toNewsViews(List<StockNewsEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = entities.stream().map(StockNewsEntity::getId).toList();
        Map<UUID, List<String>> tickersByNews = new HashMap<>();
        for (StockNewsTickerEntity link : newsTickerRepository.findByIdNewsIdIn(ids)) {
            tickersByNews.computeIfAbsent(link.getId().getNewsId(), _ -> new ArrayList<>())
                .add(link.getId().getTicker());
        }
        return entities.stream()
            .map(n -> new StockNewsView(
                n.getId(),
                n.getTitle(),
                n.getSummary(),
                n.getSourceName(),
                n.getExternalUrl(),
                n.getPublishedAt(),
                List.copyOf(tickersByNews.getOrDefault(n.getId(), List.of()))
            ))
            .toList();
    }

    public InsiderTradeView toInsiderView(InsiderTradeEntity t, Map<String, String> companyNames) {
        return new InsiderTradeView(
            t.getId(),
            t.getTicker(),
            companyNames.getOrDefault(t.getTicker(), t.getTicker()),
            t.getInsiderName(),
            t.getExecutiveRole(),
            t.getTransactionType().name(),
            t.getSharesQuantity(),
            t.getPricePerShareUsd(),
            t.getTotalValueUsd(),
            t.getTransactionDate(),
            t.getFilingDate()
        );
    }

    public InstitutionalFundSummaryView toFundSummaryView(InstitutionalFundEntity f) {
        String notice = (f.getLagDisclosureNotice() == null || f.getLagDisclosureNotice().isBlank())
            ? StocksConstants.FORM_13F_LAG_DISCLOSURE_PT
            : f.getLagDisclosureNotice();
        return new InstitutionalFundSummaryView(
            f.getId(),
            f.getFundName(),
            f.getManagerName(),
            f.getReportQuarter(),
            f.getQuarterEndDate(),
            f.getFilingDate(),
            f.getQuarterlyReturnPct(),
            f.getTotalEquityValueUsd(),
            f.getTotalPositionsCount(),
            f.getNewEntriesCount(),
            f.getIncreasedCount(),
            f.getReducedOrExitedCount(),
            notice
        );
    }

    public DividendItemView toDividendView(DividendEntity d, Map<String, String> companyNames) {
        return new DividendItemView(
            d.getId(),
            d.getTicker(),
            companyNames.getOrDefault(d.getTicker(), d.getTicker()),
            d.getExDividendDate(),
            d.getRecordDate(),
            d.getPaymentDate(),
            d.getAmountPerShareUsd(),
            d.getAnnualizedYieldPct(),
            d.getFrequency().name()
        );
    }

    public EconomicEventView toEconomicView(EconomicEventEntity e) {
        return new EconomicEventView(
            e.getId(),
            e.getEventName(),
            e.getCategory(),
            e.getEventDate(),
            e.getScheduledAtUtc(),
            StocksConstants.DISPLAY_TIMEZONE,
            e.getImportanceLevel(),
            e.getStatus().name(),
            e.getActualDisplay(),
            e.getForecastDisplay(),
            e.getPreviousDisplay()
        );
    }

    public EarningsEventView toEarningsView(EarningsEventEntity e, Map<String, String> companyNames) {
        return new EarningsEventView(
            e.getId(),
            e.getTicker(),
            companyNames.getOrDefault(e.getTicker(), e.getTicker()),
            e.getFiscalQuarter(),
            e.getReportDate(),
            e.getScheduledAtUtc(),
            StocksConstants.DISPLAY_TIMEZONE,
            e.getReleaseSession().name(),
            e.getStatus().name(),
            e.getEpsEstimate(),
            e.getEpsActual(),
            e.getEpsSurprisePct(),
            e.getRevenueEstimateUsd(),
            e.getRevenueActualUsd(),
            e.getRevenueSurprisePct(),
            e.getPriceReactionPct(),
            e.getReactionReferenceType().name()
        );
    }

    public Map<String, String> companyNameMap(Collection<StockInstrumentEntity> instruments) {
        Map<String, String> map = new HashMap<>();
        if (instruments != null) {
            for (StockInstrumentEntity i : instruments) {
                map.put(i.getTicker(), i.getCompanyName());
            }
        }
        return map;
    }
}
