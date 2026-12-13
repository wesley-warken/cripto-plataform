package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MacroIndexView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.StageColor;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StocksIntelligenceUseCase {

    AccelerationPageResult getAccelerationCards(
        String stage,
        Integer minScore,
        SectorCode sector,
        String q,
        int page,
        int size
    );

    ReportsPageResult listReports(
        String editionType,
        LocalDate dateFrom,
        LocalDate dateTo,
        int page,
        int size
    );

    DailyReportDetailView getReportById(UUID id);

    SubviewsStatusResult getSubviewsStatus();

    record ScoreBreakdownView(
        int momentumPts,
        int rsiZonePts,
        int highProximityPts,
        int relativeVolumePts,
        int catalystPts
    ) {
    }

    record AccelerationKeyMetricsView(
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        BigDecimal rsi14,
        BigDecimal distanceFromHighPct,
        BigDecimal relativeVolumeRatio
    ) {
    }

    record AccelerationCardView(
        UUID id,
        String ticker,
        String companyName,
        String sectorNamePt,
        LocalDate calculationDate,
        int score,
        AccelerationStage stage,
        StageColor stageColor,
        String stageLabelPt,
        String explanationPtBr,
        GenerationSource generationSource,
        ScoreBreakdownView scoreBreakdown,
        AccelerationKeyMetricsView keyMetrics,
        List<StockNewsView> recentNews,
        String nonAdvisoryDisclaimer
    ) {
    }

    record AccelerationPageResult(
        String nonAdvisoryDisclaimer,
        List<AccelerationCardView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record DailyReportSummaryView(
        UUID id,
        LocalDate tradingDate,
        ReportEditionType editionType,
        String editionLabelPt,
        Instant generatedAtUtc,
        String displayTimezone,
        String titlePtBr,
        GenerationSource generationSource
    ) {
    }

    record ReportStockHighlightView(
        String ticker,
        String companyName,
        BigDecimal dailyChangePct,
        String contextPtBr
    ) {
    }

    record DailyReportDetailView(
        DailyReportSummaryView summary,
        String executiveSummaryPtBr,
        List<MacroIndexView> marketIndicators,
        List<ReportStockHighlightView> stockHighlights,
        String nonAdvisoryDisclaimer
    ) {
    }

    record MarketCalendarContextView(
        boolean isTradingDayToday,
        LocalDate latestPublishedTradingDate,
        Instant nextExpectedPublicationAtUtc,
        String nonTradingDayNoticePtBr
    ) {
    }

    record ReportsPageResult(
        MarketCalendarContextView marketCalendarContext,
        DailyReportDetailView latestReport,
        String nonAdvisoryDisclaimer,
        List<DailyReportSummaryView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record SubviewsStatusResult(
        Instant evaluatedAtUtc,
        List<FreshnessView> subviews
    ) {
    }
}
