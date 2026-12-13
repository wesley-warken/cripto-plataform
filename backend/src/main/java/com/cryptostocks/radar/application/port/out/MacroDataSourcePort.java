package com.cryptostocks.radar.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MacroDataSourcePort {

    Optional<FearGreedReading> fetchFearAndGreed();

    Optional<MacroSeriesReading> fetchUsdIndexSeries();

    Optional<MacroSeriesReading> fetchGoldSeries();

    record FearGreedReading(
        BigDecimal value,
        String rawClassification,
        String sourceProvider,
        Instant observedAt
    ) {}

    record MacroSeriesReading(
        BigDecimal latestPrice,
        BigDecimal changePct24h,
        List<BigDecimal> dailyClosesAsc,
        String sourceProvider,
        Instant observedAt
    ) {}
}
