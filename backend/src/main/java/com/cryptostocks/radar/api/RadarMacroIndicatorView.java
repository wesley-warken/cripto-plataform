package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;

public record RadarMacroIndicatorView(
    MacroIndicatorKey key,
    String label,
    BigDecimal numericValue,
    String unit,
    String classification,
    BigDecimal changePct24h,
    RadarFreshnessStatus status,
    boolean stale,
    String sourceProvider,
    Instant sourceAsOf
) {}
