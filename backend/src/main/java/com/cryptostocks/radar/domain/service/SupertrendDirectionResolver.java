package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

/**
 * Deterministic Supertrend(10, 3.0) direction resolver and band state machine (FR-019):
 * - currentPrice > flipPrice -> ALTA
 * - currentPrice < flipPrice -> BAIXA
 * - currentPrice.compareTo(flipPrice) == 0 -> preserves previousDirection (never flips on exact tie).
 */
public final class SupertrendDirectionResolver {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal MULTIPLIER = new BigDecimal("3");
    private static final int MIN_BARS = 11;

    public SupertrendDirection resolveDirection(
        BigDecimal currentPrice,
        BigDecimal flipPrice,
        SupertrendDirection previousDirection
    ) {
        if (currentPrice == null || flipPrice == null) {
            return null;
        }
        int cmp = currentPrice.compareTo(flipPrice);
        if (cmp > 0) {
            return SupertrendDirection.ALTA;
        }
        if (cmp < 0) {
            return SupertrendDirection.BAIXA;
        }
        return previousDirection != null ? previousDirection : SupertrendDirection.ALTA;
    }

    /**
     * Computes final Supertrend(10, 3) direction and exact flip price from candles and ATR(10) series.
     */
    public SupertrendResult computeFromAtrSeries(
        List<OhlcvCandle> candlesAsc,
        List<BigDecimal> atrSeriesAsc,
        SupertrendDirection persistedPreviousDirection
    ) {
        if (candlesAsc == null || atrSeriesAsc == null
            || candlesAsc.size() < MIN_BARS
            || candlesAsc.size() != atrSeriesAsc.size()) {
            return new SupertrendResult(null, null);
        }

        BigDecimal prevFinalUpper = null;
        BigDecimal prevFinalLower = null;
        SupertrendDirection prevDir = persistedPreviousDirection;

        for (int i = MIN_BARS - 1; i < candlesAsc.size(); i++) {
            OhlcvCandle bar = candlesAsc.get(i);
            BigDecimal atr = atrSeriesAsc.get(i);
            if (atr == null) {
                continue;
            }
            BigDecimal hl2 = bar.highPrice().add(bar.lowPrice(), MC).divide(TWO, MC);
            BigDecimal bandOffset = MULTIPLIER.multiply(atr, MC);
            BigDecimal basicUpper = hl2.add(bandOffset, MC);
            BigDecimal basicLower = hl2.subtract(bandOffset, MC);

            BigDecimal finalUpper;
            BigDecimal finalLower;
            if (prevFinalUpper == null) {
                finalUpper = basicUpper;
                finalLower = basicLower;
            } else {
                BigDecimal prevClose = candlesAsc.get(i - 1).closePrice();
                finalUpper = (basicUpper.compareTo(prevFinalUpper) < 0 || prevClose.compareTo(prevFinalUpper) > 0)
                    ? basicUpper
                    : prevFinalUpper;
                finalLower = (basicLower.compareTo(prevFinalLower) > 0 || prevClose.compareTo(prevFinalLower) < 0)
                    ? basicLower
                    : prevFinalLower;
            }

            SupertrendDirection currentDir;
            BigDecimal close = bar.closePrice();
            if (prevDir == null) {
                currentDir = close.compareTo(finalUpper) > 0
                    ? SupertrendDirection.ALTA
                    : (close.compareTo(finalLower) < 0 ? SupertrendDirection.BAIXA : SupertrendDirection.ALTA);
            } else if (prevDir == SupertrendDirection.ALTA) {
                currentDir = resolveDirection(close, finalLower, SupertrendDirection.ALTA);
            } else {
                currentDir = resolveDirection(close, finalUpper, SupertrendDirection.BAIXA);
            }

            prevFinalUpper = finalUpper;
            prevFinalLower = finalLower;
            prevDir = currentDir;
        }

        if (prevDir == null || prevFinalLower == null || prevFinalUpper == null) {
            return new SupertrendResult(null, null);
        }

        BigDecimal flipPrice = (prevDir == SupertrendDirection.ALTA ? prevFinalLower : prevFinalUpper)
            .setScale(8, RoundingMode.HALF_EVEN);
        BigDecimal latestClose = candlesAsc.get(candlesAsc.size() - 1).closePrice();
        SupertrendDirection finalDir = resolveDirection(latestClose, flipPrice, prevDir);
        return new SupertrendResult(finalDir, flipPrice);
    }

    public record SupertrendResult(
        SupertrendDirection direction,
        BigDecimal flipPrice
    ) {}
}
