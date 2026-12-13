package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.domain.enums.CycleStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record CycleExecution(
    UUID cycleId,
    Instant startedAt,
    Instant completedAt,
    CycleStatus status,
    int assetsProcessed,
    int assetsDegraded,
    Integer binanceWeightUsed,
    Instant asOf,
    String errorSummary
) {
    public CycleExecution {
        Objects.requireNonNull(cycleId, "cycleId must not be null");
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(asOf, "asOf must not be null");
    }
}
