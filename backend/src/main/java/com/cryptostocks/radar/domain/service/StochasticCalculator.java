package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure BigDecimal Stochastic Oscillator calculator (FR-018):
 * - Fast %K(14,1): ((C - L14) / (H14 - L14)) * 100 (requires >= 14 daily bars; H14 == L14 -> 50.0000)
 * - Slow %K(14,3): SMA3(Fast %K) (requires >= 16 daily bars)
 * - Independent status zones: < 20 SOBREVENDIDO, 20 <= x <= 80 NEUTRO, > 80 SOBRECOMPRADO.
 */
public final class StochasticCalculator {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal FIFTY = new BigDecimal("50.0000");
    private static final BigDecimal THREE = new BigDecimal("3");
    private static final BigDecimal OVERSOLD = new BigDecimal("20");
    private static final BigDecimal OVERBOUGHT = new BigDecimal("80");
    private static final int PERIOD = 14;
    private static final int SLOW_SMOOTH = 3;

    public StochasticResult calculate(List<OhlcvCandle> dailyCandlesAsc) {
        if (dailyCandlesAsc == null || dailyCandlesAsc.size() < PERIOD) {
            return new StochasticResult(null, null, null, null);
        }

        int n = dailyCandlesAsc.size();
        int startIdx = Math.max(PERIOD - 1, n - SLOW_SMOOTH);
        List<BigDecimal> recentFastValues = new ArrayList<>(SLOW_SMOOTH);

        for (int i = startIdx; i < n; i++) {
            recentFastValues.add(computeFastK(dailyCandlesAsc, i));
        }

        BigDecimal fastValue = recentFastValues.get(recentFastValues.size() - 1)
            .setScale(4, RoundingMode.HALF_EVEN);
        OscillatorZone fastStatus = classify(fastValue);

        BigDecimal slowValue = null;
        OscillatorZone slowStatus = null;
        if (n >= PERIOD + SLOW_SMOOTH - 1 && recentFastValues.size() == SLOW_SMOOTH) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal k : recentFastValues) {
                sum = sum.add(k, MC);
            }
            slowValue = sum.divide(THREE, MC).setScale(4, RoundingMode.HALF_EVEN);
            slowStatus = classify(slowValue);
        }

        return new StochasticResult(fastValue, fastStatus, slowValue, slowStatus);
    }

    public OscillatorZone classify(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(OVERSOLD) < 0) {
            return OscillatorZone.SOBREVENDIDO;
        }
        if (value.compareTo(OVERBOUGHT) > 0) {
            return OscillatorZone.SOBRECOMPRADO;
        }
        return OscillatorZone.NEUTRO;
    }

    private BigDecimal computeFastK(List<OhlcvCandle> candles, int endIdx) {
        BigDecimal highestHigh = candles.get(endIdx - PERIOD + 1).highPrice();
        BigDecimal lowestLow = candles.get(endIdx - PERIOD + 1).lowPrice();
        for (int j = endIdx - PERIOD + 2; j <= endIdx; j++) {
            OhlcvCandle bar = candles.get(j);
            if (bar.highPrice().compareTo(highestHigh) > 0) {
                highestHigh = bar.highPrice();
            }
            if (bar.lowPrice().compareTo(lowestLow) < 0) {
                lowestLow = bar.lowPrice();
            }
        }
        BigDecimal range = highestHigh.subtract(lowestLow, MC);
        if (range.signum() == 0) {
            return FIFTY;
        }
        BigDecimal close = candles.get(endIdx).closePrice();
        return close.subtract(lowestLow, MC)
            .divide(range, MC)
            .multiply(HUNDRED, MC);
    }

    public record StochasticResult(
        BigDecimal fastValue,
        OscillatorZone fastStatus,
        BigDecimal slowValue,
        OscillatorZone slowStatus
    ) {}
}
