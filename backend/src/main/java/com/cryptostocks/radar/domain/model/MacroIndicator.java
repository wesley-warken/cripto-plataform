package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record MacroIndicator(
    MacroIndicatorKey indicatorKey,
    String displayLabel,
    BigDecimal numericValue,
    String unit,
    String classification,
    BigDecimal changePct24h,
    RadarFreshnessStatus status,
    String sourceProvider,
    Instant sourceAsOf,
    Instant lastAttemptAt,
    String lastErrorCode
) {
    public MacroIndicator {
        Objects.requireNonNull(indicatorKey, "indicatorKey must not be null");
        Objects.requireNonNull(displayLabel, "displayLabel must not be null");
        Objects.requireNonNull(unit, "unit must not be null");
        Objects.requireNonNull(status, "status must not be null");
    }

    public boolean isStale() {
        return status == RadarFreshnessStatus.STALE;
    }

    public MacroIndicator markDegraded(Instant attemptAt, String errorCode) {
        RadarFreshnessStatus nextStatus = this.numericValue != null
            ? RadarFreshnessStatus.STALE
            : RadarFreshnessStatus.UNAVAILABLE;
        return new MacroIndicator(
            this.indicatorKey,
            this.displayLabel,
            this.numericValue,
            this.unit,
            this.classification,
            this.changePct24h,
            nextStatus,
            this.sourceProvider,
            this.sourceAsOf,
            attemptAt,
            errorCode
        );
    }

    public MacroIndicator markFresh(
        BigDecimal newValue,
        String newClassification,
        BigDecimal newChangePct24h,
        String provider,
        Instant observedAt
    ) {
        return new MacroIndicator(
            this.indicatorKey,
            this.displayLabel,
            newValue,
            this.unit,
            newClassification,
            newChangePct24h,
            RadarFreshnessStatus.FRESH,
            provider,
            observedAt,
            observedAt,
            null
        );
    }
}
