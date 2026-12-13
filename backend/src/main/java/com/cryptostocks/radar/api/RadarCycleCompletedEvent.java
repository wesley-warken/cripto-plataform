package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RadarCycleCompletedEvent(
    UUID cycleId,
    Instant asOf,
    int assetsProcessed,
    int assetsDegraded,
    boolean stale,
    RadarFreshnessStatus freshnessStatus,
    List<String> updatedSymbols
) {
    public RadarCycleCompletedEvent {
        updatedSymbols = updatedSymbols == null ? List.of() : List.copyOf(updatedSymbols);
    }
}
