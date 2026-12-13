package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.List;

public record RadarMacroSummaryView(
    List<RadarMacroIndicatorView> indicators,
    Instant asOf
) {
    public RadarMacroSummaryView {
        indicators = indicators == null ? List.of() : List.copyOf(indicators);
    }
}
