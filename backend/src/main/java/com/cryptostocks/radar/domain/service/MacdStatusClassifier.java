package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.SignedDirection;
import java.math.BigDecimal;

/**
 * Deterministic MACD / MACD Signal classifier (FR-021):
 * - macdLine > signalLine -> POSITIVO
 * - macdLine < signalLine -> NEGATIVO
 * - exact tie preserves previousStatus (default NEGATIVO when no prior status).
 * Stablecoins (USDT, USDC, PYUSD) are explicitly preserved and classified with the exact same rule.
 */
public final class MacdStatusClassifier {

    public SignedDirection classify(
        BigDecimal macdLine,
        BigDecimal signalLine,
        SignedDirection previousStatus
    ) {
        if (macdLine == null || signalLine == null) {
            return null;
        }
        int cmp = macdLine.compareTo(signalLine);
        if (cmp > 0) {
            return SignedDirection.POSITIVO;
        }
        if (cmp < 0) {
            return SignedDirection.NEGATIVO;
        }
        return previousStatus != null ? previousStatus : SignedDirection.NEGATIVO;
    }
}
