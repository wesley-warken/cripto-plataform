package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.DividendItemView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EconomicEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InstitutionalFundSummaryView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MacroIndexView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.SectorTileView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksEnums.HighlightCategory;
import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface StocksOverviewUseCase {

    OverviewResult getOverview(SectorPeriod sectorPeriod);

    HighlightsExpandedResult getExpandedHighlights(HighlightCategory category, int page, int size);

    SectorDetailResult getSectorConstituents(SectorCode sector, SectorPeriod period);

    record HighlightStockView(
        String ticker,
        String companyName,
        String sectorNamePt,
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        PriceDirection priceDirection,
        BigDecimal dailyVolume,
        BigDecimal dollarVolumeUsd,
        BigDecimal marketCapUsd,
        LiquidityTier liquidityTier,
        boolean lowLiquidityWarning
    ) {
    }

    record HighlightsBundle(
        List<HighlightStockView> gainers,
        List<HighlightStockView> losers,
        List<HighlightStockView> mostActive
    ) {
    }

    record ShortInterestItemView(
        String ticker,
        String companyName,
        BigDecimal shortInterestPct,
        BigDecimal shortRatioDays
    ) {
    }

    record RsiSummaryItemView(
        String ticker,
        String companyName,
        BigDecimal rsi14,
        BigDecimal priceUsd,
        BigDecimal dailyChangePct
    ) {
    }

    record RsiExtremesView(
        List<RsiSummaryItemView> oversold,
        List<RsiSummaryItemView> overbought
    ) {
    }

    record UsIpoItemView(
        String ticker,
        String companyName,
        String exchange,
        LocalDate expectedDate,
        String priceRangeDisplay,
        String status
    ) {
    }

    record UsEventsAndIposView(
        List<EconomicEventView> upcomingEvents,
        List<UsIpoItemView> upcomingIpos
    ) {
    }

    record OverviewSummaryBlocks(
        List<ShortInterestItemView> shortInterest,
        List<InsiderTradeView> insiders,
        List<InstitutionalFundSummaryView> institutionalFunds,
        RsiExtremesView rsiExtremes,
        List<StockNewsView> latestNews,
        UsEventsAndIposView usEventsAndIpos,
        List<DividendItemView> topDividendPayers
    ) {
    }

    record OverviewResult(
        String marketFocusLabelPt,
        List<MacroIndexView> macroIndices,
        HighlightsBundle highlights,
        List<SectorTileView> sectorHeatmap,
        OverviewSummaryBlocks summaryBlocks,
        FreshnessView freshness,
        Map<String, FreshnessView> blockFreshness
    ) {
    }

    record HighlightsExpandedResult(
        HighlightCategory category,
        String volumeDirectionHintPt,
        List<HighlightStockView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record SectorConstituentView(
        String ticker,
        String companyName,
        BigDecimal priceUsd,
        BigDecimal periodReturnPct,
        BigDecimal dailyChangePct,
        BigDecimal marketCapUsd
    ) {
    }

    record SectorDetailResult(
        SectorTileView sector,
        List<SectorConstituentView> constituents,
        FreshnessView freshness
    ) {
    }
}
