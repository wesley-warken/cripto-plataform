package com.cryptostocks.platform.domain.social;

import java.time.Instant;
import java.util.Objects;

public record SocialSourceStatus(
    String sourceCode,
    String displayName,
    SocialSourceTier sourceTier,
    SocialSourceAvailabilityStatus availabilityStatus,
    boolean degraded,
    String userNoticePtBr,
    Instant lastSuccessAt,
    Instant lastAttemptAt,
    Instant nextRetryAt,
    Instant updatedAt
) {
    public SocialSourceStatus {
        Objects.requireNonNull(sourceCode, "sourceCode must not be null");
        if (sourceCode.isBlank() || sourceCode.length() > 32) {
            throw new IllegalArgumentException("sourceCode must be 1..32 chars");
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        if (displayName.isBlank() || displayName.length() > 80) {
            throw new IllegalArgumentException("displayName must be 1..80 chars");
        }
        Objects.requireNonNull(sourceTier, "sourceTier must not be null");
        Objects.requireNonNull(availabilityStatus, "availabilityStatus must not be null");
        if (userNoticePtBr != null && userNoticePtBr.length() > 400) {
            userNoticePtBr = userNoticePtBr.substring(0, 400);
        }
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public SocialSourceStatus withPreservedLastSuccess(Instant previousLastSuccessAt) {
        if (this.lastSuccessAt != null || previousLastSuccessAt == null) {
            return this;
        }
        return new SocialSourceStatus(
            sourceCode,
            displayName,
            sourceTier,
            availabilityStatus,
            degraded,
            userNoticePtBr,
            previousLastSuccessAt,
            lastAttemptAt,
            nextRetryAt,
            updatedAt
        );
    }
}
