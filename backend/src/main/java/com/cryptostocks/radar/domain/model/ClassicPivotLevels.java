package com.cryptostocks.radar.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Classic Daily Pivot Points enforcing the mathematical invariant:
 * {@code support3 <= support2 <= support1 <= pivotPoint <= resistance1 <= resistance2 <= resistance3}.
 */
public record ClassicPivotLevels(
    BigDecimal pivotPoint,
    BigDecimal support1,
    BigDecimal support2,
    BigDecimal support3,
    BigDecimal resistance1,
    BigDecimal resistance2,
    BigDecimal resistance3
) {
    public ClassicPivotLevels {
        Objects.requireNonNull(pivotPoint, "pivotPoint must not be null");
        Objects.requireNonNull(support1, "support1 must not be null");
        Objects.requireNonNull(support2, "support2 must not be null");
        Objects.requireNonNull(support3, "support3 must not be null");
        Objects.requireNonNull(resistance1, "resistance1 must not be null");
        Objects.requireNonNull(resistance2, "resistance2 must not be null");
        Objects.requireNonNull(resistance3, "resistance3 must not be null");
        if (support3.compareTo(support2) > 0
            || support2.compareTo(support1) > 0
            || support1.compareTo(pivotPoint) > 0
            || pivotPoint.compareTo(resistance1) > 0
            || resistance1.compareTo(resistance2) > 0
            || resistance2.compareTo(resistance3) > 0) {
            throw new IllegalArgumentException(
                "Pivot Point ordering invariant violated: S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3"
            );
        }
    }
}
