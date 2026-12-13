package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

public interface StocksMarketUseCase {

    MarketPageResult queryMarket(MarketScreenerQuery query);

    record MarketScreenerQuery(
        String search,
        SectorCode sector,
        BigDecimal peMin,
        BigDecimal peMax,
        BigDecimal roeMin,
        BigDecimal roeMax,
        BigDecimal rsiMin,
        BigDecimal rsiMax,
        BigDecimal dailyChangeMin,
        BigDecimal dailyChangeMax,
        BigDecimal distanceFromHighMin,
        BigDecimal distanceFromHighMax,
        Integer daysToEarningsMax,
        String sort,
        int page,
        int size
    ) {
    }

    record MarketPageResult(
        List<MarketStockRowView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    /**
     * Strict anti-SQLi allowlist mapping OpenAPI sort fields to JPQL expressions (with NULLS LAST).
     */
    enum MarketSortField {
        ticker("i.ticker"),
        companyName("i.companyName"),
        sector("i.sectorNamePt"),
        priceUsd("q.priceUsd"),
        dailyChangePct("q.dailyChangePct"),
        marketCapUsd("q.marketCapUsd"),
        change12mPct("q.change12mPct"),
        peRatio("q.peRatio"),
        roePct("q.roePct"),
        oscillation1yPct("q.oscillation1yPct"),
        rsi14("q.rsi14"),
        distanceFromHighPct("q.distanceFromHighPct"),
        daysToNextEarnings("q.daysToNextEarnings");

        private final String jpqlExpr;

        MarketSortField(String jpqlExpr) {
            this.jpqlExpr = jpqlExpr;
        }

        public String jpqlExpr() {
            return jpqlExpr;
        }

        public static ParsedSort parse(String rawSort) {
            if (rawSort == null || rawSort.isBlank()) {
                return new ParsedSort(marketCapUsd, false);
            }
            String trimmed = rawSort.trim();
            String[] parts = trimmed.split(",", -1);
            if (parts.length != 2) {
                throw StocksDomainException.invalidSortField(trimmed);
            }
            MarketSortField field = null;
            for (MarketSortField candidate : values()) {
                if (candidate.name().equals(parts[0].trim())) {
                    field = candidate;
                    break;
                }
            }
            if (field == null) {
                throw StocksDomainException.invalidSortField(trimmed);
            }
            String dir = parts[1].trim().toLowerCase(Locale.ROOT);
            if ("asc".equals(dir)) {
                return new ParsedSort(field, true);
            }
            if ("desc".equals(dir)) {
                return new ParsedSort(field, false);
            }
            throw StocksDomainException.invalidSortField(trimmed);
        }
    }

    record ParsedSort(MarketSortField field, boolean ascending) {
    }
}
