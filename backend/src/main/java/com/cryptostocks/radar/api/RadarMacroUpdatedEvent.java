package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.Set;

public record RadarMacroUpdatedEvent(
    Instant updatedAt,
    Set<MacroIndicatorKey> refreshedIndicators,
    Set<MacroIndicatorKey> degradedIndicators
) {
    public RadarMacroUpdatedEvent {
        refreshedIndicators = refreshedIndicators == null ? Set.of() : Set.copyOf(refreshedIndicators);
        degradedIndicators = degradedIndicators == null ? Set.of() : Set.copyOf(degradedIndicators);
    }
}
