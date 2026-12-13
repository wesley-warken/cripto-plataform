package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record IndicatorHistoryRecord(
    String symbol,
    Instant recordedAt,
    UUID cycleId,
    BigDecimal currentPriceUsd,
    TrendLevel trend1h,
    TrendLevel trendShortTerm,
    TrendLevel trendMediumTerm,
    TrendLevel trendLongTerm,
    SupertrendDirection supertrend1hDir,
    SupertrendDirection supertrend4hDir,
    SupertrendDirection supertrend1dDir,
    SupertrendDirection supertrend1wDir,
    SignedDirection macdStatus,
    BigDecimal rsi4h,
    BigDecimal rsi1d
) {}
