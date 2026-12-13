package com.cryptostocks.radar.domain.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure BigDecimal calculator for:
 * - BTC x ALT compounded relative strength: ((1 + r_alt) / (1 + r_btc) - 1) * 100
 * - Performance returns: ((close_t - close_{t-k}) / close_{t-k}) * 100
 * - Intraday 1h and 4h percentage changes.
 */
public final class BtcRelativeStrengthCalculator {

    public static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_PCT = new BigDecimal("0.0000");

    public BigDecimal calculateReturnPct(List<BigDecimal> closesAsc, int lookbackBars) {
        if (closesAsc == null || lookbackBars <= 0 || closesAsc.size() <= lookbackBars) {
            return null;
        }
        BigDecimal current = closesAsc.get(closesAsc.size() - 1);
        BigDecimal base = closesAsc.get(closesAsc.size() - 1 - lookbackBars);
        return calculateReturnPct(current, base);
    }

    public BigDecimal calculateReturnPct(BigDecimal currentClose, BigDecimal baseClose) {
        if (currentClose == null || baseClose == null || baseClose.signum() <= 0) {
            return null;
        }
        return currentClose.subtract(baseClose, MC)
            .divide(baseClose, MC)
            .multiply(HUNDRED, MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }

    public BigDecimal calculateBtcRelativePct(String symbol, BigDecimal altReturnPct, BigDecimal btcReturnPct) {
        if ("BTC".equalsIgnoreCase(symbol)) {
            return ZERO_PCT;
        }
        if (altReturnPct == null || btcReturnPct == null) {
            return null;
        }
        BigDecimal rAlt = altReturnPct.divide(HUNDRED, MC);
        BigDecimal rBtc = btcReturnPct.divide(HUNDRED, MC);
        BigDecimal onePlusBtc = BigDecimal.ONE.add(rBtc, MC);
        if (onePlusBtc.signum() <= 0) {
            return null;
        }
        BigDecimal onePlusAlt = BigDecimal.ONE.add(rAlt, MC);
        return onePlusAlt.divide(onePlusBtc, MC)
            .subtract(BigDecimal.ONE, MC)
            .multiply(HUNDRED, MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }
}
