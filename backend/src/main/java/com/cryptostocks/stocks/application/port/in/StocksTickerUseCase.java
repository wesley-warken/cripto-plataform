package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EarningsEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.OhlcvPointView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksEnums.ChartRange;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface StocksTickerUseCase {

    TickerSearchResult searchTickers(String query, boolean includeOnDemand, int limit);

    boolean isTickerCachedLocally(String ticker);

    TickerDetailResult getTickerDetail(String ticker, ChartRange chartRange);

    CompareStocksResult compareStocks(List<String> rawTickers, ChartRange range);

    record TickerSearchItemView(
        String ticker,
        String companyName,
        String exchange,
        String sectorNamePt,
        BigDecimal priceUsd,
        boolean top200
    ) {
    }

    record TickerSearchResult(
        List<TickerSearchItemView> items,
        boolean queriedExternalSource
    ) {
    }

    record InstrumentSummaryView(
        String ticker,
        String companyName,
        String exchange,
        SectorCode sectorCode,
        String sectorNamePt,
        String industryName,
        LocalDate ipoDate,
        boolean top200
    ) {
    }

    record TickerDetailMetricsView(
        MarketStockRowView baseRow,
        BigDecimal high52wUsd,
        BigDecimal low52wUsd,
        BigDecimal shortInterestPct,
        BigDecimal shortRatioDays,
        BigDecimal dividendYieldPct,
        Instant quoteAsOfUtc,
        Instant fundamentalsAsOfUtc,
        Instant shortInterestAsOfUtc
    ) {
    }

    record QualitativeContextView(
        List<String> favorPoints,
        List<String> attentionPoints,
        List<String> riskPoints,
        GenerationSource generationSource,
        Instant generatedAtUtc,
        String nonAdvisoryDisclaimer
    ) {
    }

    record FiveYearOverviewView(
        boolean hasFullFiveYears,
        int historySpanDays,
        LocalDate firstAvailableDate,
        String partialHistoryNoticePtBr,
        BigDecimal totalReturnPct,
        BigDecimal fiveYearHighUsd,
        BigDecimal fiveYearLowUsd,
        List<OhlcvPointView> points
    ) {
    }

    record TickerDetailResult(
        InstrumentSummaryView instrument,
        TickerDetailMetricsView metrics,
        List<OhlcvPointView> chartSeries,
        QualitativeContextView qualitativeContext,
        List<EarningsEventView> earningsHistory,
        EarningsEventView nextEarnings,
        List<InsiderTradeView> recentInsiders,
        List<StockNewsView> companyNews,
        FiveYearOverviewView fiveYearOverview,
        String nonAdvisoryDisclaimer,
        FreshnessView freshness,
        Map<String, FreshnessView> sectionFreshness
    ) {
    }

    record NormalizedPointView(
        LocalDate tradeDate,
        BigDecimal normalizedReturnPct,
        BigDecimal closeUsd
    ) {
    }

    record NormalizedSeriesView(
        String ticker,
        String companyName,
        List<NormalizedPointView> points
    ) {
    }

    record CompareStocksResult(
        int maxAllowedTickers,
        ChartRange range,
        List<NormalizedSeriesView> normalizedSeries,
        List<MarketStockRowView> sideBySideMetrics,
        FreshnessView freshness
    ) {
    }
}
