package com.cryptostocks.stocks.domain.model;

import java.time.Instant;
import java.util.Objects;

public record SubviewFreshness(
    String subviewKey,
    StocksEnums.CadenceTier cadenceTier,
    StocksEnums.FreshnessStatus status,
    Instant lastValidAsOfUtc,
    Instant lastAttemptAt,
    String activeProvider,
    String userNoticePtBr
) {
    public SubviewFreshness {
        Objects.requireNonNull(subviewKey, "subviewKey must not be null");
        Objects.requireNonNull(cadenceTier, "cadenceTier must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(lastAttemptAt, "lastAttemptAt must not be null");
        Objects.requireNonNull(activeProvider, "activeProvider must not be null");
    }

    public boolean stale() {
        return status != StocksEnums.FreshnessStatus.FRESH;
    }
}
