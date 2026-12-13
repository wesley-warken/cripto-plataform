package com.cryptostocks.stocks.api;

import java.math.BigDecimal;
import java.time.Instant;

public record StockSpotQuoteDto(
    String ticker,
    String companyName,
    String sectorCode,
    BigDecimal priceUsd,
    BigDecimal dailyChangePct,
    BigDecimal marketCapUsd,
    String marketStatus,
    Instant asOfUtc,
    boolean stale
) {
}
