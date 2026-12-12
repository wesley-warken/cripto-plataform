package com.cryptostocks.platform.domain.deepchart;

import java.util.Locale;

/**
 * Optional market classification hint supplied alongside a Deep Chart upload (V073 / openapi.yaml).
 */
public enum DeepChartMarketHint {
    AUTO,
    CRYPTO,
    STOCK;

    public static DeepChartMarketHint fromNullable(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "AUTO" -> AUTO;
            case "CRYPTO" -> CRYPTO;
            case "STOCK" -> STOCK;
            default -> throw new IllegalArgumentException(
                "marketHint inválido: valores permitidos são AUTO, CRYPTO ou STOCK."
            );
        };
    }
}
