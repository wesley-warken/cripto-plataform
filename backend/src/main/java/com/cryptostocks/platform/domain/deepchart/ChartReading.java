package com.cryptostocks.platform.domain.deepchart;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure domain representation of a structured technical reading extracted from a market chart image.
 * Strictly uses BigDecimal for support and resistance price regions (zero double/float) and
 * enforces empty price regions whenever the numerical price scale was not legibly detected.
 */
public record ChartReading(
    String detectedSymbol,
    String detectedTimeframe,
    boolean priceScaleDetected,
    PredominantTrend predominantTrend,
    List<ObservedPattern> observedPatterns,
    List<PriceRegion> supportRegions,
    List<PriceRegion> resistanceRegions,
    String technicalSummary,
    String partialScaleNotice
) {
    public ChartReading {
        observedPatterns = observedPatterns == null ? List.of() : List.copyOf(observedPatterns);
        if (!priceScaleDetected) {
            supportRegions = List.of();
            resistanceRegions = List.of();
        } else {
            supportRegions = supportRegions == null ? List.of() : List.copyOf(supportRegions);
            resistanceRegions = resistanceRegions == null ? List.of() : List.copyOf(resistanceRegions);
        }
    }

    public static ChartReading empty() {
        return new ChartReading(
            null,
            null,
            false,
            null,
            List.of(),
            List.of(),
            List.of(),
            null,
            null
        );
    }

    public enum PredominantTrend {
        BULLISH,
        BEARISH,
        SIDEWAYS,
        INCONCLUSIVE;

        public static PredominantTrend fromNullable(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "BULLISH" -> BULLISH;
                case "BEARISH" -> BEARISH;
                case "SIDEWAYS" -> SIDEWAYS;
                default -> INCONCLUSIVE;
            };
        }
    }

    public enum ConfidenceLabel {
        ALTA,
        MEDIA,
        BAIXA;

        public static ConfidenceLabel fromNullable(String raw) {
            if (raw == null || raw.isBlank()) {
                return MEDIA;
            }
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "ALTA", "HIGH" -> ALTA;
                case "BAIXA", "LOW" -> BAIXA;
                default -> MEDIA;
            };
        }
    }

    public record ObservedPattern(
        String name,
        String description,
        ConfidenceLabel confidenceLabel
    ) {
        public ObservedPattern {
            Objects.requireNonNull(name, "pattern name must not be null");
            if (name.isBlank()) {
                throw new IllegalArgumentException("pattern name must not be blank");
            }
            description = description == null ? "" : description.trim();
            confidenceLabel = confidenceLabel == null ? ConfidenceLabel.MEDIA : confidenceLabel;
        }
    }

    public record PriceRegion(
        BigDecimal priceLow,
        BigDecimal priceHigh,
        String note
    ) {
        public PriceRegion {
            Objects.requireNonNull(priceLow, "priceLow must not be null");
            Objects.requireNonNull(priceHigh, "priceHigh must not be null");
            if (priceLow.compareTo(BigDecimal.ZERO) <= 0 || priceHigh.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("price bounds must be strictly positive");
            }
            if (priceLow.compareTo(priceHigh) > 0) {
                BigDecimal swap = priceLow;
                priceLow = priceHigh;
                priceHigh = swap;
            }
            note = note == null || note.isBlank()
                ? "Região observada no eixo de preços visível"
                : note.trim();
        }
    }
}
