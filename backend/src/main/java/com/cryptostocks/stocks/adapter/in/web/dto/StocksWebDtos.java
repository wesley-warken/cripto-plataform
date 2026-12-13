package com.cryptostocks.stocks.adapter.in.web.dto;

import com.cryptostocks.stocks.application.port.in.StocksEventsUseCase;
import com.cryptostocks.stocks.application.port.in.StocksInstitutionalUseCase;
import com.cryptostocks.stocks.application.port.in.StocksIntelligenceUseCase;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable OpenAPI 3.1 REST DTO records for /api/v1/stocks/**.
 * Serializes all financial/technical BigDecimals as exact DecimalString values (zero float/double, zero @Entity).
 */
public final class StocksWebDtos {

    private StocksWebDtos() {
    }

    public static String dec(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped.toPlainString();
    }

    public record SubviewFreshnessDto(
        String subviewKey,
        String cadenceTier,
        String status,
        boolean stale,
        Instant lastValidAsOfUtc,
        String activeProvider,
        String displayTimezone,
        String userNoticePtBr
    ) {
        public static SubviewFreshnessDto from(StocksUseCaseModels.FreshnessView v) {
            return new SubviewFreshnessDto(
                v.subviewKey(),
                v.cadenceTier().name(),
                v.status().name(),
                v.stale(),
                v.lastValidAsOfUtc(),
                v.activeProvider(),
                v.displayTimezone(),
                v.userNoticePtBr()
            );
        }
    }

    public record MacroIndexDto(
        String indexCode,
        String displayName,
        String currentValue,
        String dailyChangePct,
        String unitCurrency,
        String marketStatus,
        Instant referenceAsOfUtc
    ) {
        public static MacroIndexDto from(StocksUseCaseModels.MacroIndexView v) {
            return new MacroIndexDto(
                v.indexCode().name(),
                v.displayName(),
                dec(v.currentValue()),
                dec(v.dailyChangePct()),
                v.unitCurrency(),
                v.marketStatus().name(),
                v.referenceAsOfUtc()
            );
        }
    }

    public record HighlightStockItemDto(
        String ticker,
        String companyName,
        String sectorNamePt,
        String priceUsd,
        String dailyChangePct,
        String priceDirection,
        String dailyVolume,
        String dollarVolumeUsd,
        String marketCapUsd,
        String liquidityTier,
        boolean lowLiquidityWarning
    ) {
        public static HighlightStockItemDto from(StocksOverviewUseCase.HighlightStockView v) {
            return new HighlightStockItemDto(
                v.ticker(),
                v.companyName(),
                v.sectorNamePt(),
                dec(v.priceUsd()),
                dec(v.dailyChangePct()),
                v.priceDirection().name(),
                dec(v.dailyVolume()),
                dec(v.dollarVolumeUsd()),
                dec(v.marketCapUsd()),
                v.liquidityTier().name(),
                v.lowLiquidityWarning()
            );
        }
    }

    public record SectorHeatmapTileDto(
        String sectorCode,
        String sectorNamePt,
        String period,
        String returnPct,
        int monitoredStockCount,
        boolean smallSampleWarning,
        String leaderTicker,
        String laggardTicker
    ) {
        public static SectorHeatmapTileDto from(StocksUseCaseModels.SectorTileView v) {
            return new SectorHeatmapTileDto(
                v.sectorCode().name(),
                v.sectorNamePt(),
                v.period().name(),
                dec(v.returnPct()),
                v.monitoredStockCount(),
                v.smallSampleWarning(),
                v.leaderTicker(),
                v.laggardTicker()
            );
        }
    }

    public record HighlightsDto(
        List<HighlightStockItemDto> gainers,
        List<HighlightStockItemDto> losers,
        List<HighlightStockItemDto> mostActive
    ) {
    }

    public record ShortInterestItemDto(
        String ticker,
        String companyName,
        String shortInterestPct,
        String shortRatioDays
    ) {
    }

    public record RsiSummaryItemDto(
        String ticker,
        String companyName,
        String rsi14,
        String priceUsd,
        String dailyChangePct
    ) {
    }

    public record RsiExtremesDto(
        List<RsiSummaryItemDto> oversold,
        List<RsiSummaryItemDto> overbought
    ) {
    }

    public record UsIpoItemDto(
        String ticker,
        String companyName,
        String exchange,
        LocalDate expectedDate,
        String priceRangeDisplay,
        String status
    ) {
    }

    public record UsEventsAndIposDto(
        List<EconomicEventDto> upcomingEvents,
        List<UsIpoItemDto> upcomingIpos
    ) {
    }

    public record OverviewSummaryBlocksDto(
        List<ShortInterestItemDto> shortInterest,
        List<InsiderTradeDto> insiders,
        List<InstitutionalFundSummaryDto> institutionalFunds,
        RsiExtremesDto rsiExtremes,
        List<StockNewsItemDto> latestNews,
        UsEventsAndIposDto usEventsAndIpos,
        List<DividendItemDto> topDividendPayers
    ) {
    }

    public record OverviewResponse(
        String marketFocusLabelPt,
        List<MacroIndexDto> macroIndices,
        HighlightsDto highlights,
        List<SectorHeatmapTileDto> sectorHeatmap,
        OverviewSummaryBlocksDto summaryBlocks,
        SubviewFreshnessDto freshness,
        Map<String, SubviewFreshnessDto> blockFreshness
    ) {
        public static OverviewResponse from(StocksOverviewUseCase.OverviewResult r) {
            Map<String, SubviewFreshnessDto> blocks = new LinkedHashMap<>();
            r.blockFreshness().forEach((k, v) -> blocks.put(k, SubviewFreshnessDto.from(v)));
            var sb = r.summaryBlocks();
            return new OverviewResponse(
                r.marketFocusLabelPt(),
                r.macroIndices().stream().map(MacroIndexDto::from).toList(),
                new HighlightsDto(
                    r.highlights().gainers().stream().map(HighlightStockItemDto::from).toList(),
                    r.highlights().losers().stream().map(HighlightStockItemDto::from).toList(),
                    r.highlights().mostActive().stream().map(HighlightStockItemDto::from).toList()
                ),
                r.sectorHeatmap().stream().map(SectorHeatmapTileDto::from).toList(),
                new OverviewSummaryBlocksDto(
                    sb.shortInterest().stream().map(s -> new ShortInterestItemDto(s.ticker(), s.companyName(), dec(s.shortInterestPct()), dec(s.shortRatioDays()))).toList(),
                    sb.insiders().stream().map(InsiderTradeDto::from).toList(),
                    sb.institutionalFunds().stream().map(InstitutionalFundSummaryDto::from).toList(),
                    new RsiExtremesDto(
                        sb.rsiExtremes().oversold().stream().map(x -> new RsiSummaryItemDto(x.ticker(), x.companyName(), dec(x.rsi14()), dec(x.priceUsd()), dec(x.dailyChangePct()))).toList(),
                        sb.rsiExtremes().overbought().stream().map(x -> new RsiSummaryItemDto(x.ticker(), x.companyName(), dec(x.rsi14()), dec(x.priceUsd()), dec(x.dailyChangePct()))).toList()
                    ),
                    sb.latestNews().stream().map(StockNewsItemDto::from).toList(),
                    new UsEventsAndIposDto(
                        sb.usEventsAndIpos().upcomingEvents().stream().map(EconomicEventDto::from).toList(),
                        sb.usEventsAndIpos().upcomingIpos().stream().map(i -> new UsIpoItemDto(i.ticker(), i.companyName(), i.exchange(), i.expectedDate(), i.priceRangeDisplay(), i.status())).toList()
                    ),
                    sb.topDividendPayers().stream().map(DividendItemDto::from).toList()
                ),
                SubviewFreshnessDto.from(r.freshness()),
                Map.copyOf(blocks)
            );
        }
    }

    public record HighlightsExpandedResponse(
        String category,
        String volumeDirectionHintPt,
        List<HighlightStockItemDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static HighlightsExpandedResponse from(StocksOverviewUseCase.HighlightsExpandedResult r) {
            return new HighlightsExpandedResponse(
                r.category().name(),
                r.volumeDirectionHintPt(),
                r.items().stream().map(HighlightStockItemDto::from).toList(),
                r.page(),
                r.size(),
                r.totalElements(),
                r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record SectorConstituentDto(
        String ticker,
        String companyName,
        String priceUsd,
        String periodReturnPct,
        String dailyChangePct,
        String marketCapUsd
    ) {
    }

    public record SectorDetailResponse(
        SectorHeatmapTileDto sector,
        List<SectorConstituentDto> constituents,
        SubviewFreshnessDto freshness
    ) {
        public static SectorDetailResponse from(StocksOverviewUseCase.SectorDetailResult r) {
            return new SectorDetailResponse(
                SectorHeatmapTileDto.from(r.sector()),
                r.constituents().stream().map(c -> new SectorConstituentDto(
                    c.ticker(), c.companyName(), dec(c.priceUsd()), dec(c.periodReturnPct()), dec(c.dailyChangePct()), dec(c.marketCapUsd())
                )).toList(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record MarketStockRowDto(
        String ticker,
        String companyName,
        String sectorCode,
        String sectorNamePt,
        String priceUsd,
        String dailyChangePct,
        String marketCapUsd,
        String change12mPct,
        String peRatio,
        String roePct,
        String oscillation1yPct,
        String rsi14,
        String distanceFromHighPct,
        Integer daysToNextEarnings,
        String marketStatus
    ) {
        public static MarketStockRowDto from(StocksUseCaseModels.MarketStockRowView v) {
            return new MarketStockRowDto(
                v.ticker(),
                v.companyName(),
                v.sectorCode().name(),
                v.sectorNamePt(),
                dec(v.priceUsd()),
                dec(v.dailyChangePct()),
                dec(v.marketCapUsd()),
                dec(v.change12mPct()),
                dec(v.peRatio()),
                dec(v.roePct()),
                dec(v.oscillation1yPct()),
                dec(v.rsi14()),
                dec(v.distanceFromHighPct()),
                v.daysToNextEarnings(),
                v.marketStatus().name()
            );
        }
    }

    public record MarketPageResponse(
        List<MarketStockRowDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static MarketPageResponse from(StocksMarketUseCase.MarketPageResult r) {
            return new MarketPageResponse(
                r.items().stream().map(MarketStockRowDto::from).toList(),
                r.page(),
                r.size(),
                r.totalElements(),
                r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record TickerSearchItemDto(
        String ticker,
        String companyName,
        String exchange,
        String sectorNamePt,
        String priceUsd,
        boolean top200
    ) {
    }

    public record TickerSearchResponse(
        List<TickerSearchItemDto> items,
        boolean queriedExternalSource
    ) {
        public static TickerSearchResponse from(StocksTickerUseCase.TickerSearchResult r) {
            return new TickerSearchResponse(
                r.items().stream().map(i -> new TickerSearchItemDto(
                    i.ticker(), i.companyName(), i.exchange(), i.sectorNamePt(), dec(i.priceUsd()), i.top200()
                )).toList(),
                r.queriedExternalSource()
            );
        }
    }

    public record OhlcvPointDto(
        LocalDate tradeDate,
        String open,
        String high,
        String low,
        String close,
        String adjustedClose,
        String volume
    ) {
        public static OhlcvPointDto from(StocksUseCaseModels.OhlcvPointView v) {
            return new OhlcvPointDto(
                v.tradeDate(), dec(v.open()), dec(v.high()), dec(v.low()), dec(v.close()), dec(v.adjustedClose()), dec(v.volume())
            );
        }
    }

    public record QualitativeContextDto(
        List<String> favorPoints,
        List<String> attentionPoints,
        List<String> riskPoints,
        String generationSource,
        Instant generatedAtUtc,
        String nonAdvisoryDisclaimer
    ) {
    }

    public record FiveYearOverviewDto(
        boolean hasFullFiveYears,
        int historySpanDays,
        LocalDate firstAvailableDate,
        String partialHistoryNoticePtBr,
        String totalReturnPct,
        String fiveYearHighUsd,
        String fiveYearLowUsd,
        List<OhlcvPointDto> points
    ) {
    }

    public record TickerInstrumentDto(
        String ticker,
        String companyName,
        String exchange,
        String sectorCode,
        String sectorNamePt,
        String industryName,
        LocalDate ipoDate,
        boolean top200
    ) {
    }

    public record TickerDetailMetricsDto(
        String ticker,
        String companyName,
        String sectorCode,
        String sectorNamePt,
        String priceUsd,
        String dailyChangePct,
        String marketCapUsd,
        String change12mPct,
        String peRatio,
        String roePct,
        String oscillation1yPct,
        String rsi14,
        String distanceFromHighPct,
        Integer daysToNextEarnings,
        String marketStatus,
        String high52wUsd,
        String low52wUsd,
        String shortInterestPct,
        String shortRatioDays,
        String dividendYieldPct,
        Instant quoteAsOfUtc,
        Instant fundamentalsAsOfUtc,
        Instant shortInterestAsOfUtc
    ) {
        public static TickerDetailMetricsDto from(StocksTickerUseCase.TickerDetailMetricsView m) {
            var b = m.baseRow();
            return new TickerDetailMetricsDto(
                b.ticker(), b.companyName(), b.sectorCode().name(), b.sectorNamePt(),
                dec(b.priceUsd()), dec(b.dailyChangePct()), dec(b.marketCapUsd()), dec(b.change12mPct()),
                dec(b.peRatio()), dec(b.roePct()), dec(b.oscillation1yPct()), dec(b.rsi14()),
                dec(b.distanceFromHighPct()), b.daysToNextEarnings(), b.marketStatus().name(),
                dec(m.high52wUsd()), dec(m.low52wUsd()), dec(m.shortInterestPct()), dec(m.shortRatioDays()),
                dec(m.dividendYieldPct()), m.quoteAsOfUtc(), m.fundamentalsAsOfUtc(), m.shortInterestAsOfUtc()
            );
        }
    }

    public record TickerDetailResponse(
        TickerInstrumentDto instrument,
        TickerDetailMetricsDto metrics,
        List<OhlcvPointDto> chartSeries,
        QualitativeContextDto qualitativeContext,
        List<EarningsEventDto> earningsHistory,
        EarningsEventDto nextEarnings,
        List<InsiderTradeDto> recentInsiders,
        List<StockNewsItemDto> companyNews,
        FiveYearOverviewDto fiveYearOverview,
        String nonAdvisoryDisclaimer,
        SubviewFreshnessDto freshness,
        Map<String, SubviewFreshnessDto> sectionFreshness
    ) {
        public static TickerDetailResponse from(StocksTickerUseCase.TickerDetailResult r) {
            var i = r.instrument();
            var q = r.qualitativeContext();
            var fy = r.fiveYearOverview();
            Map<String, SubviewFreshnessDto> sections = new LinkedHashMap<>();
            r.sectionFreshness().forEach((k, v) -> sections.put(k, SubviewFreshnessDto.from(v)));
            return new TickerDetailResponse(
                new TickerInstrumentDto(i.ticker(), i.companyName(), i.exchange(), i.sectorCode().name(), i.sectorNamePt(), i.industryName(), i.ipoDate(), i.top200()),
                TickerDetailMetricsDto.from(r.metrics()),
                r.chartSeries().stream().map(OhlcvPointDto::from).toList(),
                new QualitativeContextDto(q.favorPoints(), q.attentionPoints(), q.riskPoints(), q.generationSource().name(), q.generatedAtUtc(), q.nonAdvisoryDisclaimer()),
                r.earningsHistory().stream().map(EarningsEventDto::from).toList(),
                r.nextEarnings() != null ? EarningsEventDto.from(r.nextEarnings()) : null,
                r.recentInsiders().stream().map(InsiderTradeDto::from).toList(),
                r.companyNews().stream().map(StockNewsItemDto::from).toList(),
                new FiveYearOverviewDto(
                    fy.hasFullFiveYears(), fy.historySpanDays(), fy.firstAvailableDate(), fy.partialHistoryNoticePtBr(),
                    dec(fy.totalReturnPct()), dec(fy.fiveYearHighUsd()), dec(fy.fiveYearLowUsd()),
                    fy.points().stream().map(OhlcvPointDto::from).toList()
                ),
                r.nonAdvisoryDisclaimer(),
                SubviewFreshnessDto.from(r.freshness()),
                Map.copyOf(sections)
            );
        }
    }

    public record NormalizedPointDto(LocalDate tradeDate, String normalizedReturnPct, String closeUsd) {
    }

    public record NormalizedSeriesDto(String ticker, String companyName, List<NormalizedPointDto> points) {
    }

    public record CompareStocksResponse(
        int maxAllowedTickers,
        String range,
        List<NormalizedSeriesDto> normalizedSeries,
        List<MarketStockRowDto> sideBySideMetrics,
        SubviewFreshnessDto freshness
    ) {
        public static CompareStocksResponse from(StocksTickerUseCase.CompareStocksResult r) {
            return new CompareStocksResponse(
                r.maxAllowedTickers(),
                r.range().name(),
                r.normalizedSeries().stream().map(s -> new NormalizedSeriesDto(
                    s.ticker(),
                    s.companyName(),
                    s.points().stream().map(p -> new NormalizedPointDto(p.tradeDate(), dec(p.normalizedReturnPct()), dec(p.closeUsd()))).toList()
                )).toList(),
                r.sideBySideMetrics().stream().map(MarketStockRowDto::from).toList(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record EarningsEventDto(
        UUID id,
        String ticker,
        String companyName,
        String fiscalQuarter,
        LocalDate reportDate,
        Instant scheduledAtUtc,
        String displayTimezone,
        String releaseSession,
        String status,
        String epsEstimate,
        String epsActual,
        String epsSurprisePct,
        String revenueEstimateUsd,
        String revenueActualUsd,
        String revenueSurprisePct,
        String priceReactionPct,
        String reactionReferenceType
    ) {
        public static EarningsEventDto from(StocksUseCaseModels.EarningsEventView v) {
            return new EarningsEventDto(
                v.id(), v.ticker(), v.companyName(), v.fiscalQuarter(), v.reportDate(), v.scheduledAtUtc(),
                v.displayTimezone(), v.releaseSession(), v.status(),
                dec(v.epsEstimate()), dec(v.epsActual()), dec(v.epsSurprisePct()),
                dec(v.revenueEstimateUsd()), dec(v.revenueActualUsd()), dec(v.revenueSurprisePct()),
                dec(v.priceReactionPct()), v.reactionReferenceType()
            );
        }
    }

    public record EarningsPageResponse(
        String horizon,
        List<EarningsEventDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static EarningsPageResponse from(StocksEventsUseCase.EarningsPageResult r) {
            return new EarningsPageResponse(
                r.horizon().name(),
                r.items().stream().map(EarningsEventDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record StockNewsItemDto(
        UUID id,
        String title,
        String summary,
        String sourceName,
        String externalUrl,
        Instant publishedAtUtc,
        List<String> relatedTickers
    ) {
        public static StockNewsItemDto from(StocksUseCaseModels.StockNewsView v) {
            return new StockNewsItemDto(
                v.id(), v.title(), v.summary(), v.sourceName(), v.externalUrl(), v.publishedAtUtc(), v.relatedTickers()
            );
        }
    }

    public record NewsPageResponse(
        List<StockNewsItemDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static NewsPageResponse from(StocksEventsUseCase.NewsPageResult r) {
            return new NewsPageResponse(
                r.items().stream().map(StockNewsItemDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record EconomicEventDto(
        UUID id,
        String eventName,
        String category,
        LocalDate eventDate,
        Instant scheduledAtUtc,
        String displayTimezone,
        int importanceLevel,
        String status,
        String actualDisplay,
        String forecastDisplay,
        String previousDisplay
    ) {
        public static EconomicEventDto from(StocksUseCaseModels.EconomicEventView v) {
            return new EconomicEventDto(
                v.id(), v.eventName(), v.category(), v.eventDate(), v.scheduledAtUtc(),
                v.displayTimezone(), v.importanceLevel(), v.status(),
                v.actualDisplay(), v.forecastDisplay(), v.previousDisplay()
            );
        }
    }

    public record EconomicCalendarResponse(
        String displayTimezone,
        List<EconomicEventDto> items,
        String emptyPeriodMessagePtBr,
        SubviewFreshnessDto freshness
    ) {
        public static EconomicCalendarResponse from(StocksEventsUseCase.EconomicCalendarResult r) {
            return new EconomicCalendarResponse(
                r.displayTimezone(),
                r.items().stream().map(EconomicEventDto::from).toList(),
                r.emptyPeriodMessagePtBr(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record InsiderTradeDto(
        UUID id,
        String ticker,
        String companyName,
        String insiderName,
        String executiveRole,
        String transactionType,
        String sharesQuantity,
        String pricePerShareUsd,
        String totalValueUsd,
        LocalDate transactionDate,
        LocalDate filingDate
    ) {
        public static InsiderTradeDto from(StocksUseCaseModels.InsiderTradeView v) {
            return new InsiderTradeDto(
                v.id(), v.ticker(), v.companyName(), v.insiderName(), v.executiveRole(), v.transactionType(),
                dec(v.sharesQuantity()), dec(v.pricePerShareUsd()), dec(v.totalValueUsd()),
                v.transactionDate(), v.filingDate()
            );
        }
    }

    public record InsidersPageResponse(
        List<InsiderTradeDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static InsidersPageResponse from(StocksInstitutionalUseCase.InsidersPageResult r) {
            return new InsidersPageResponse(
                r.items().stream().map(InsiderTradeDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record InstitutionalFundSummaryDto(
        UUID id,
        String fundName,
        String managerName,
        String reportQuarter,
        LocalDate quarterEndDate,
        LocalDate filingDate,
        String quarterlyReturnPct,
        String totalEquityValueUsd,
        int totalPositionsCount,
        int newEntriesCount,
        int increasedCount,
        int reducedOrExitedCount,
        String lagDisclosureNotice
    ) {
        public static InstitutionalFundSummaryDto from(StocksUseCaseModels.InstitutionalFundSummaryView v) {
            return new InstitutionalFundSummaryDto(
                v.id(), v.fundName(), v.managerName(), v.reportQuarter(), v.quarterEndDate(), v.filingDate(),
                dec(v.quarterlyReturnPct()), dec(v.totalEquityValueUsd()),
                v.totalPositionsCount(), v.newEntriesCount(), v.increasedCount(), v.reducedOrExitedCount(),
                v.lagDisclosureNotice()
            );
        }
    }

    public record FundsPageResponse(
        String global13fLagDisclosurePtBr,
        List<InstitutionalFundSummaryDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static FundsPageResponse from(StocksInstitutionalUseCase.FundsPageResult r) {
            return new FundsPageResponse(
                r.global13fLagDisclosurePtBr(),
                r.items().stream().map(InstitutionalFundSummaryDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record FundHoldingItemDto(
        String ticker,
        String issuerName,
        String cusip,
        String portfolioWeightPct,
        String positionValueUsd,
        String sharesHeld,
        String changeType,
        String sharesChangePct,
        String periodPerformancePct
    ) {
    }

    public record FundHoldingsResponse(
        InstitutionalFundSummaryDto fund,
        List<FundHoldingItemDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static FundHoldingsResponse from(StocksInstitutionalUseCase.FundHoldingsResult r) {
            return new FundHoldingsResponse(
                InstitutionalFundSummaryDto.from(r.fund()),
                r.items().stream().map(h -> new FundHoldingItemDto(
                    h.ticker(), h.issuerName(), h.cusip(), dec(h.portfolioWeightPct()),
                    dec(h.positionValueUsd()), dec(h.sharesHeld()), h.changeType(),
                    dec(h.sharesChangePct()), dec(h.periodPerformancePct())
                )).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record EtfSummaryDto(
        String ticker,
        String name,
        String category,
        String themeLabelPt,
        String priceUsd,
        String dailyChangePct,
        String aumUsd,
        String expenseRatioPct,
        String dividendYieldPct,
        int constituentsCount
    ) {
        public static EtfSummaryDto from(StocksInstitutionalUseCase.EtfSummaryView v) {
            return new EtfSummaryDto(
                v.ticker(), v.name(), v.category(), v.themeLabelPt(),
                dec(v.priceUsd()), dec(v.dailyChangePct()), dec(v.aumUsd()),
                dec(v.expenseRatioPct()), dec(v.dividendYieldPct()), v.constituentsCount()
            );
        }
    }

    public record EtfsPageResponse(
        List<EtfSummaryDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static EtfsPageResponse from(StocksInstitutionalUseCase.EtfsPageResult r) {
            return new EtfsPageResponse(
                r.items().stream().map(EtfSummaryDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record EtfConstituentItemDto(
        String constituentTicker,
        String constituentName,
        String weightPct,
        String sharesHeld,
        LocalDate asOfDate
    ) {
    }

    public record EtfConstituentsResponse(
        EtfSummaryDto etf,
        List<EtfConstituentItemDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static EtfConstituentsResponse from(StocksInstitutionalUseCase.EtfConstituentsResult r) {
            return new EtfConstituentsResponse(
                EtfSummaryDto.from(r.etf()),
                r.items().stream().map(c -> new EtfConstituentItemDto(
                    c.constituentTicker(), c.constituentName(), dec(c.weightPct()), dec(c.sharesHeld()), c.asOfDate()
                )).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record DividendItemDto(
        UUID id,
        String ticker,
        String companyName,
        LocalDate exDividendDate,
        LocalDate recordDate,
        LocalDate paymentDate,
        String amountPerShareUsd,
        String annualizedYieldPct,
        String frequency
    ) {
        public static DividendItemDto from(StocksUseCaseModels.DividendItemView v) {
            return new DividendItemDto(
                v.id(), v.ticker(), v.companyName(), v.exDividendDate(), v.recordDate(), v.paymentDate(),
                dec(v.amountPerShareUsd()), dec(v.annualizedYieldPct()), v.frequency()
            );
        }
    }

    public record DividendsPageResponse(
        List<DividendItemDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static DividendsPageResponse from(StocksInstitutionalUseCase.DividendsPageResult r) {
            return new DividendsPageResponse(
                r.items().stream().map(DividendItemDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record ScoreBreakdownDto(
        int momentumPts,
        int rsiZonePts,
        int highProximityPts,
        int relativeVolumePts,
        int catalystPts
    ) {
    }

    public record AccelerationKeyMetricsDto(
        String priceUsd,
        String dailyChangePct,
        String rsi14,
        String distanceFromHighPct,
        String relativeVolumeRatio
    ) {
    }

    public record AccelerationCardDto(
        UUID id,
        String ticker,
        String companyName,
        String sectorNamePt,
        LocalDate calculationDate,
        int score,
        String stage,
        String stageColor,
        String stageLabelPt,
        String explanationPtBr,
        String generationSource,
        ScoreBreakdownDto scoreBreakdown,
        AccelerationKeyMetricsDto keyMetrics,
        List<StockNewsItemDto> recentNews,
        String nonAdvisoryDisclaimer
    ) {
        public static AccelerationCardDto from(StocksIntelligenceUseCase.AccelerationCardView v) {
            var b = v.scoreBreakdown();
            var km = v.keyMetrics();
            return new AccelerationCardDto(
                v.id(), v.ticker(), v.companyName(), v.sectorNamePt(), v.calculationDate(), v.score(),
                v.stage().name(), v.stageColor().name(), v.stageLabelPt(), v.explanationPtBr(),
                v.generationSource().name(),
                new ScoreBreakdownDto(b.momentumPts(), b.rsiZonePts(), b.highProximityPts(), b.relativeVolumePts(), b.catalystPts()),
                new AccelerationKeyMetricsDto(dec(km.priceUsd()), dec(km.dailyChangePct()), dec(km.rsi14()), dec(km.distanceFromHighPct()), dec(km.relativeVolumeRatio())),
                v.recentNews().stream().map(StockNewsItemDto::from).toList(),
                v.nonAdvisoryDisclaimer()
            );
        }
    }

    public record AccelerationPageResponse(
        String nonAdvisoryDisclaimer,
        List<AccelerationCardDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static AccelerationPageResponse from(StocksIntelligenceUseCase.AccelerationPageResult r) {
            return new AccelerationPageResponse(
                r.nonAdvisoryDisclaimer(),
                r.items().stream().map(AccelerationCardDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record DailyReportSummaryDto(
        UUID id,
        LocalDate tradingDate,
        String editionType,
        String editionLabelPt,
        Instant generatedAtUtc,
        String displayTimezone,
        String titlePtBr,
        String generationSource
    ) {
        public static DailyReportSummaryDto from(StocksIntelligenceUseCase.DailyReportSummaryView v) {
            return new DailyReportSummaryDto(
                v.id(), v.tradingDate(), v.editionType().name(), v.editionLabelPt(),
                v.generatedAtUtc(), v.displayTimezone(), v.titlePtBr(), v.generationSource().name()
            );
        }
    }

    public record ReportStockHighlightDto(
        String ticker,
        String companyName,
        String dailyChangePct,
        String contextPtBr
    ) {
    }

    public record DailyReportDetailResponse(
        DailyReportSummaryDto summary,
        String executiveSummaryPtBr,
        List<MacroIndexDto> marketIndicators,
        List<ReportStockHighlightDto> stockHighlights,
        String nonAdvisoryDisclaimer
    ) {
        public static DailyReportDetailResponse from(StocksIntelligenceUseCase.DailyReportDetailView v) {
            return new DailyReportDetailResponse(
                DailyReportSummaryDto.from(v.summary()),
                v.executiveSummaryPtBr(),
                v.marketIndicators().stream().map(MacroIndexDto::from).toList(),
                v.stockHighlights().stream().map(h -> new ReportStockHighlightDto(
                    h.ticker(), h.companyName(), dec(h.dailyChangePct()), h.contextPtBr()
                )).toList(),
                v.nonAdvisoryDisclaimer()
            );
        }
    }

    public record MarketCalendarContextDto(
        boolean isTradingDayToday,
        LocalDate latestPublishedTradingDate,
        Instant nextExpectedPublicationAtUtc,
        String nonTradingDayNoticePtBr
    ) {
    }

    public record ReportsPageResponse(
        MarketCalendarContextDto marketCalendarContext,
        DailyReportDetailResponse latestReport,
        String nonAdvisoryDisclaimer,
        List<DailyReportSummaryDto> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        SubviewFreshnessDto freshness
    ) {
        public static ReportsPageResponse from(StocksIntelligenceUseCase.ReportsPageResult r) {
            var ctx = r.marketCalendarContext();
            return new ReportsPageResponse(
                new MarketCalendarContextDto(ctx.isTradingDayToday(), ctx.latestPublishedTradingDate(), ctx.nextExpectedPublicationAtUtc(), ctx.nonTradingDayNoticePtBr()),
                r.latestReport() != null ? DailyReportDetailResponse.from(r.latestReport()) : null,
                r.nonAdvisoryDisclaimer(),
                r.items().stream().map(DailyReportSummaryDto::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                SubviewFreshnessDto.from(r.freshness())
            );
        }
    }

    public record SubviewsStatusResponse(
        Instant evaluatedAtUtc,
        List<SubviewFreshnessDto> subviews
    ) {
        public static SubviewsStatusResponse from(StocksIntelligenceUseCase.SubviewsStatusResult r) {
            return new SubviewsStatusResponse(
                r.evaluatedAtUtc(),
                r.subviews().stream().map(SubviewFreshnessDto::from).toList()
            );
        }
    }
}
