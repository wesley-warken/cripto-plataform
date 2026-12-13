package com.cryptostocks.radar.application.port.in;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.EmptyReason;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator.RawCondition;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface QueryRadarViewUseCase {

    RadarQueryResult queryView(RadarQueryCommand command);

    RadarMetadataSummary getMetadata();

    record RadarQueryCommand(
        RadarViewKey viewKey,
        List<RawCondition> conditions,
        boolean favoritesOnly,
        String search,
        CurrencyCode requestedCurrency,
        String sort,
        int page,
        int size,
        MovingAverageType maType,
        boolean onlyTriggered
    ) {}

    record RadarQueryResult(
        List<AssetTechnicalSnapshot> items,
        Set<String> favoriteSymbols,
        int page,
        int size,
        long totalElements,
        int totalPages,
        Instant asOf,
        boolean stale,
        RadarFreshnessStatus dataStatus,
        CurrencyCode currency,
        BigDecimal usdToDisplayRate,
        boolean favoritesOnly,
        int activeConditionsCount,
        boolean contradictoryFiltersDetected,
        EmptyReason emptyReason,
        MovingAverageType maType,
        String nonAdvisoryNotice
    ) {}

    record RadarMetadataSummary(
        int universeSize,
        int indicatorCadenceMinutes,
        int macroCadenceMinutes,
        Instant latestCycleAsOf,
        RadarFreshnessStatus dataStatus,
        String nonAdvisoryNotice
    ) {}
}
