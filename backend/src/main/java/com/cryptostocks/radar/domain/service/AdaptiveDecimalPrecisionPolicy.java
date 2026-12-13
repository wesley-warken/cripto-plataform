package com.cryptostocks.radar.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Deterministic adaptive decimal precision policy (FR-026):
 * - price >= 1000.00 -> 2 decimal places
 * - 1.00 <= price < 1000.00 -> minimum 2, expanded up to 4 if adjacent reference levels collide
 * - price < 1.00 -> smallest scale in [4..8] preserving >= 4 significant digits after leading zeros
 *   and distinguishing adjacent reference levels (capped at 8).
 */
public final class AdaptiveDecimalPrecisionPolicy {

    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal THOUSAND = new BigDecimal("1000");

    public int resolveDecimalPlaces(BigDecimal price, BigDecimal... adjacentLevels) {
        if (price == null || price.signum() <= 0) {
            return 2;
        }
        BigDecimal abs = price.abs();
        if (abs.compareTo(THOUSAND) >= 0) {
            return 2;
        }

        int minScale;
        int maxScale;
        if (abs.compareTo(ONE) >= 0) {
            minScale = 2;
            maxScale = 4;
        } else {
            int leadingZeros = countLeadingFractionZeros(abs);
            minScale = Math.max(4, Math.min(8, leadingZeros + 4));
            maxScale = 8;
        }

        List<BigDecimal> nonNullLevels = new ArrayList<>();
        if (adjacentLevels != null) {
            for (BigDecimal level : adjacentLevels) {
                if (level != null) {
                    nonNullLevels.add(level);
                }
            }
        }
        if (nonNullLevels.size() < 2) {
            return minScale;
        }

        List<BigDecimal> distinctSorted = nonNullLevels.stream()
            .sorted(Comparator.naturalOrder())
            .toList();

        for (int scale = minScale; scale <= maxScale; scale++) {
            if (!hasAdjacentCollision(distinctSorted, scale)) {
                return scale;
            }
        }
        return maxScale;
    }

    private int countLeadingFractionZeros(BigDecimal absUnderOne) {
        BigDecimal normalized = absUnderOne.stripTrailingZeros();
        // For x < 1: scale - precision = number of zeros immediately after decimal point
        int zeros = normalized.scale() - normalized.precision();
        return Math.max(0, zeros);
    }

    private boolean hasAdjacentCollision(List<BigDecimal> sortedLevels, int scale) {
        for (int i = 1; i < sortedLevels.size(); i++) {
            BigDecimal prev = sortedLevels.get(i - 1);
            BigDecimal curr = sortedLevels.get(i);
            if (prev.compareTo(curr) == 0) {
                continue;
            }
            BigDecimal prevRounded = prev.setScale(scale, RoundingMode.HALF_UP);
            BigDecimal currRounded = curr.setScale(scale, RoundingMode.HALF_UP);
            if (prevRounded.compareTo(currRounded) == 0) {
                return true;
            }
        }
        return false;
    }
}
