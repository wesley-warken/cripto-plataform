package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import java.math.BigDecimal;

/**
 * Classifies US stocks by market cap liquidity tier and flags small-cap / low-liquidity warnings (FR-003).
 */
public final class LiquidityClassifier {

    private static final BigDecimal MEGA_THRESHOLD = new BigDecimal("200000000000");
    private static final BigDecimal LARGE_THRESHOLD = new BigDecimal("10000000000");
    private static final BigDecimal MID_THRESHOLD = new BigDecimal("2000000000");
    private static final BigDecimal LOW_DOLLAR_VOL_THRESHOLD = new BigDecimal("10000000");

    public LiquidityTier classifyTier(BigDecimal marketCapUsd) {
        if (marketCapUsd == null) {
            return LiquidityTier.SMALL;
        }
        if (marketCapUsd.compareTo(MEGA_THRESHOLD) >= 0) {
            return LiquidityTier.MEGA;
        }
        if (marketCapUsd.compareTo(LARGE_THRESHOLD) >= 0) {
            return LiquidityTier.LARGE;
        }
        if (marketCapUsd.compareTo(MID_THRESHOLD) >= 0) {
            return LiquidityTier.MID;
        }
        return LiquidityTier.SMALL;
    }

    public boolean isLowLiquidityWarning(BigDecimal marketCapUsd, BigDecimal avgDollarVolume30dUsd) {
        if (marketCapUsd == null || marketCapUsd.compareTo(MID_THRESHOLD) < 0) {
            return true;
        }
        return avgDollarVolume30dUsd != null && avgDollarVolume30dUsd.compareTo(LOW_DOLLAR_VOL_THRESHOLD) < 0;
    }

    public PriceDirection classifyDirection(BigDecimal dailyChangePct) {
        if (dailyChangePct == null) {
            return PriceDirection.FLAT;
        }
        int cmp = dailyChangePct.compareTo(BigDecimal.ZERO);
        if (cmp > 0) {
            return PriceDirection.UP;
        }
        if (cmp < 0) {
            return PriceDirection.DOWN;
        }
        return PriceDirection.FLAT;
    }
}
