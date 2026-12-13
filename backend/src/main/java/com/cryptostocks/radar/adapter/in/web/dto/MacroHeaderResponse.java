package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import java.time.Instant;
import java.util.List;

public record MacroHeaderResponse(
    List<MacroIndicatorItem> indicators,
    int refreshCadenceMinutes,
    Instant asOf,
    String nonAdvisoryNotice
) {
    public record MacroIndicatorItem(
        MacroIndicatorKey key,
        String label,
        String numericValue,
        String unit,
        String classification,
        String changePct24h,
        RadarFreshnessStatus status,
        boolean stale,
        String sourceProvider,
        Instant sourceAsOf,
        String unavailableMessage
    ) {}
}
