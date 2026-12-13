package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.RelativePosition;
import java.math.BigDecimal;

/**
 * Deterministic moving average alignment classifier (FR-023, FR-024):
 * - fast > slow -> ACIMA
 * - fast <= slow -> ABAIXO
 * - either null (insufficient history) -> null (rendered as '—' and sorted NULLS LAST).
 */
public final class MovingAverageAlignmentCalculator {

    public RelativePosition compareFastVsSlow(BigDecimal fastValue, BigDecimal slowValue) {
        if (fastValue == null || slowValue == null) {
            return null;
        }
        return fastValue.compareTo(slowValue) > 0
            ? RelativePosition.ACIMA
            : RelativePosition.ABAIXO;
    }
}
