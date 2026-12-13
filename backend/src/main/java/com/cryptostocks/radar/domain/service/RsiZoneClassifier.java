package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.OscillatorZone;
import java.math.BigDecimal;

/**
 * Deterministic RSI(14) zone classifier (FR-017):
 * - RSI < 30.0000 -> SOBREVENDIDO
 * - 30.0000 <= RSI <= 70.0000 -> NEUTRO (exact boundary inclusive)
 * - RSI > 70.0000 -> SOBRECOMPRADO
 */
public final class RsiZoneClassifier {

    private static final BigDecimal OVERSOLD_THRESHOLD = new BigDecimal("30");
    private static final BigDecimal OVERBOUGHT_THRESHOLD = new BigDecimal("70");

    public OscillatorZone classify(BigDecimal rsiValue) {
        if (rsiValue == null) {
            return null;
        }
        if (rsiValue.compareTo(OVERSOLD_THRESHOLD) < 0) {
            return OscillatorZone.SOBREVENDIDO;
        }
        if (rsiValue.compareTo(OVERBOUGHT_THRESHOLD) > 0) {
            return OscillatorZone.SOBRECOMPRADO;
        }
        return OscillatorZone.NEUTRO;
    }
}
