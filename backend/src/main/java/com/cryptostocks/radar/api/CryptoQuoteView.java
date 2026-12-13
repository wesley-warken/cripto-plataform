package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;

public record CryptoQuoteView(
    String symbol,
    String name,
    boolean isStablecoin,
    int marketCapRank,
    BigDecimal priceUsd,
    BigDecimal marketCapUsd,
    BigDecimal volume24hUsd,
    BigDecimal changePct1h,
    BigDecimal changePct24h,
    BigDecimal changePct7d,
    BigDecimal changePct30d,
    int decimalPlaces,
    RadarFreshnessStatus status,
    Instant asOf
) {}
