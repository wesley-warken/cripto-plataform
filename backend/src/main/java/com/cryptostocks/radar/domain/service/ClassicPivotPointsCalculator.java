package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.model.ClassicPivotLevels;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Deterministic Classic Daily Pivot Points calculator (FR-025):
 * Uses previous closed UTC daily candle (H, L, C):
 * - PP = (H + L + C) / 3
 * - R1 = 2*PP - L   | S1 = 2*PP - H
 * - R2 = PP + (H-L) | S2 = PP - (H-L)
 * - R3 = H + 2*(PP-L) | S3 = L - 2*(H-PP)
 * Guarantees S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3 for any valid candle (L <= C <= H).
 */
public final class ClassicPivotPointsCalculator {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal THREE = new BigDecimal("3");

    public ClassicPivotLevels calculate(OhlcvCandle previousClosedDailyCandle) {
        if (previousClosedDailyCandle == null) {
            return null;
        }
        return calculate(
            previousClosedDailyCandle.highPrice(),
            previousClosedDailyCandle.lowPrice(),
            previousClosedDailyCandle.closePrice()
        );
    }

    public ClassicPivotLevels calculate(BigDecimal high, BigDecimal low, BigDecimal close) {
        if (high == null || low == null || close == null) {
            return null;
        }
        if (low.compareTo(high) > 0 || close.compareTo(low) < 0 || close.compareTo(high) > 0) {
            throw new IllegalArgumentException("Invalid OHLC bounds for Pivot Points: expected low <= close <= high");
        }

        BigDecimal pp = high.add(low, MC).add(close, MC).divide(THREE, MC);
        BigDecimal range = high.subtract(low, MC);

        BigDecimal r1 = TWO.multiply(pp, MC).subtract(low, MC);
        BigDecimal s1 = TWO.multiply(pp, MC).subtract(high, MC);

        BigDecimal r2 = pp.add(range, MC);
        BigDecimal s2 = pp.subtract(range, MC);

        BigDecimal r3 = high.add(TWO.multiply(pp.subtract(low, MC), MC), MC);
        BigDecimal s3 = low.subtract(TWO.multiply(high.subtract(pp, MC), MC), MC);

        return new ClassicPivotLevels(
            scale8(pp),
            scale8(s1),
            scale8(s2),
            scale8(s3),
            scale8(r1),
            scale8(r2),
            scale8(r3)
        );
    }

    private BigDecimal scale8(BigDecimal value) {
        return value.setScale(8, RoundingMode.HALF_EVEN);
    }
}
