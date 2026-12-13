package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksConstants;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure BigDecimal evaluator for fundamental and 52-week technical metrics (FR-011).
 * Never stores synthetic 0 or -1 for invalid P/L or ROE; returns null for "—" / "N/A".
 */
public final class FundamentalMetricEvaluator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public BigDecimal computePeRatio(BigDecimal priceUsd, BigDecimal epsTtm) {
        if (priceUsd == null || epsTtm == null || priceUsd.compareTo(BigDecimal.ZERO) <= 0
            || epsTtm.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return priceUsd.divide(epsTtm, StocksConstants.DECIMAL_MC).setScale(4, RoundingMode.HALF_EVEN);
    }

    public BigDecimal computeRoePct(BigDecimal netIncomeUsd, BigDecimal shareholdersEquityUsd) {
        if (netIncomeUsd == null || shareholdersEquityUsd == null
            || shareholdersEquityUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return netIncomeUsd
            .divide(shareholdersEquityUsd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }

    public BigDecimal computeOscillation1yPct(BigDecimal high52wUsd, BigDecimal low52wUsd) {
        if (high52wUsd == null || low52wUsd == null || low52wUsd.compareTo(BigDecimal.ZERO) <= 0
            || high52wUsd.compareTo(low52wUsd) < 0) {
            return null;
        }
        return high52wUsd.subtract(low52wUsd)
            .divide(low52wUsd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }

    public BigDecimal computeDistanceFromHighPct(BigDecimal priceUsd, BigDecimal high52wUsd) {
        if (priceUsd == null || high52wUsd == null || high52wUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal raw = priceUsd.subtract(high52wUsd)
            .divide(high52wUsd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
        return raw.compareTo(BigDecimal.ZERO) > 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN) : raw;
    }

    public BigDecimal computeDailyChangePct(BigDecimal priceUsd, BigDecimal previousCloseUsd) {
        if (priceUsd == null || previousCloseUsd == null || previousCloseUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
        }
        return priceUsd.subtract(previousCloseUsd)
            .divide(previousCloseUsd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }

    /**
     * Derives USD market cap delta from current market cap and period percentage change.
     */
    public BigDecimal computeMarketCapDeltaUsd(BigDecimal currentMarketCapUsd, BigDecimal periodChangePct) {
        if (currentMarketCapUsd == null || periodChangePct == null
            || currentMarketCapUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal factor = BigDecimal.ONE.add(periodChangePct.divide(HUNDRED, StocksConstants.DECIMAL_MC));
        if (factor.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal priorMarketCap = currentMarketCapUsd.divide(factor, StocksConstants.DECIMAL_MC);
        return currentMarketCapUsd.subtract(priorMarketCap).setScale(2, RoundingMode.HALF_EVEN);
    }
}
