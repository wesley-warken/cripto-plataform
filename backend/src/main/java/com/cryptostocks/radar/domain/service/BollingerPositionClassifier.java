package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.RelativePosition;
import java.math.BigDecimal;

/**
 * Deterministic Bollinger Bands(20, 2.0σ) position classifier (FR-022):
 * - upperPosition: ACIMA if price > upperBand, else ABAIXO
 * - lowerPosition: ACIMA if price >= lowerBand, else ABAIXO
 * Inside bands = (ABAIXO, ACIMA).
 */
public final class BollingerPositionClassifier {

    public BollingerPositions classify(BigDecimal currentPrice, BigDecimal upperBand, BigDecimal lowerBand) {
        if (currentPrice == null || upperBand == null || lowerBand == null) {
            return new BollingerPositions(null, null);
        }
        RelativePosition upperPos = currentPrice.compareTo(upperBand) > 0
            ? RelativePosition.ACIMA
            : RelativePosition.ABAIXO;
        RelativePosition lowerPos = currentPrice.compareTo(lowerBand) >= 0
            ? RelativePosition.ACIMA
            : RelativePosition.ABAIXO;
        return new BollingerPositions(upperPos, lowerPos);
    }

    public record BollingerPositions(
        RelativePosition upperPosition,
        RelativePosition lowerPosition
    ) {}
}
