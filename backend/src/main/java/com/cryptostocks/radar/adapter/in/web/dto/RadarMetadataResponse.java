package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import java.time.Instant;
import java.util.List;

public record RadarMetadataResponse(
    int universeSize,
    int indicatorCadenceMinutes,
    int macroCadenceMinutes,
    Instant latestCycleAsOf,
    RadarFreshnessStatus dataStatus,
    String nonAdvisoryNotice,
    List<ViewMetadataItem> views
) {
    public record ViewMetadataItem(
        String viewKey,
        String label,
        String endpoint,
        List<ChartOverlay> defaultOverlays,
        List<FilterableColumnItem> filterableColumns
    ) {}

    public record FilterableColumnItem(
        String field,
        String label,
        FilterValueType valueType,
        List<FilterOperator> allowedOperators,
        List<String> allowedValues
    ) {}
}
