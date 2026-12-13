package com.cryptostocks.stocks.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Deterministic Acceleration Score (0..100) and informational stage classification.
 */
public record AccelerationScore(
    int score,
    StocksEnums.AccelerationStage stage,
    StocksEnums.StageColor stageColor,
    String stageLabelPt,
    ComponentBreakdown breakdown,
    BigDecimal relativeVolumeRatio
) {
    public AccelerationScore {
        if (score < 0 || score > 100) {
            throw StocksDomainException.validationError("Score de Aceleração deve estar entre 0 e 100.");
        }
        Objects.requireNonNull(stage, "stage must not be null");
        Objects.requireNonNull(stageColor, "stageColor must not be null");
        Objects.requireNonNull(stageLabelPt, "stageLabelPt must not be null");
        Objects.requireNonNull(breakdown, "breakdown must not be null");
    }

    public record ComponentBreakdown(
        int momentumPts,
        int rsiZonePts,
        int highProximityPts,
        int relativeVolumePts,
        int catalystPts
    ) {
        public int total() {
            return momentumPts + rsiZonePts + highProximityPts + relativeVolumePts + catalystPts;
        }
    }
}
