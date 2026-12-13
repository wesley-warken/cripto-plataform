package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.EmptyReason;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.shared.domain.CurrencyCode;
import java.time.Instant;
import java.util.List;

public record RadarPageResponse<T>(
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant asOf,
    boolean stale,
    RadarFreshnessStatus dataStatus,
    CurrencyCode currency,
    boolean favoritesOnly,
    int activeConditionsCount,
    boolean contradictoryFiltersDetected,
    EmptyReason emptyReason,
    String nonAdvisoryNotice,
    List<T> items
) {
    public record MovingAveragesPageResponse(
        int page,
        int size,
        long totalElements,
        int totalPages,
        Instant asOf,
        boolean stale,
        RadarFreshnessStatus dataStatus,
        CurrencyCode currency,
        boolean favoritesOnly,
        int activeConditionsCount,
        boolean contradictoryFiltersDetected,
        EmptyReason emptyReason,
        String nonAdvisoryNotice,
        MovingAverageType maType,
        List<RadarViewRows.MovingAveragesRow> items
    ) {}

    public record SupportResistancePageResponse(
        int page,
        int size,
        long totalElements,
        int totalPages,
        Instant asOf,
        boolean stale,
        RadarFreshnessStatus dataStatus,
        CurrencyCode currency,
        boolean favoritesOnly,
        int activeConditionsCount,
        boolean contradictoryFiltersDetected,
        EmptyReason emptyReason,
        String nonAdvisoryNotice,
        String method,
        List<RadarViewRows.SupportResistanceRow> items
    ) {}
}
