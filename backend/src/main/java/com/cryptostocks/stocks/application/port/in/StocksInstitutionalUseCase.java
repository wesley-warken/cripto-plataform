package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.DividendItemView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InstitutionalFundSummaryView;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StocksInstitutionalUseCase {

    InsidersPageResult getInsiders(
        String q,
        String ticker,
        String transactionType,
        LocalDate dateFrom,
        LocalDate dateTo,
        String sort,
        int page,
        int size
    );

    FundsPageResult listFunds(String q, int page, int size);

    FundHoldingsResult getFundHoldings(UUID fundId, String changeType, String q, int page, int size);

    EtfsPageResult listEtfs(String category, String q, int page, int size);

    EtfConstituentsResult getEtfConstituents(String ticker, String q, int page, int size);

    DividendsPageResult getDividends(
        String q,
        BigDecimal minYield,
        LocalDate dateFrom,
        LocalDate dateTo,
        String sort,
        int page,
        int size
    );

    record InsidersPageResult(
        List<InsiderTradeView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record FundsPageResult(
        String global13fLagDisclosurePtBr,
        List<InstitutionalFundSummaryView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record FundHoldingItemView(
        String ticker,
        String issuerName,
        String cusip,
        BigDecimal portfolioWeightPct,
        BigDecimal positionValueUsd,
        BigDecimal sharesHeld,
        String changeType,
        BigDecimal sharesChangePct,
        BigDecimal periodPerformancePct
    ) {
    }

    record FundHoldingsResult(
        InstitutionalFundSummaryView fund,
        List<FundHoldingItemView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record EtfSummaryView(
        String ticker,
        String name,
        String category,
        String themeLabelPt,
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        BigDecimal aumUsd,
        BigDecimal expenseRatioPct,
        BigDecimal dividendYieldPct,
        int constituentsCount
    ) {
    }

    record EtfsPageResult(
        List<EtfSummaryView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record EtfConstituentView(
        String constituentTicker,
        String constituentName,
        BigDecimal weightPct,
        BigDecimal sharesHeld,
        LocalDate asOfDate
    ) {
    }

    record EtfConstituentsResult(
        EtfSummaryView etf,
        List<EtfConstituentView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record DividendsPageResult(
        List<DividendItemView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }
}
