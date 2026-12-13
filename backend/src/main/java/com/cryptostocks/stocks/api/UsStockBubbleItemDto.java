package com.cryptostocks.stocks.api;

import java.math.BigDecimal;

public record UsStockBubbleItemDto(
    int marketCapRank,
    String ticker,
    String companyName,
    String sectorCode,
    BigDecimal priceUsd,
    BigDecimal marketCapUsd,
    BigDecimal change1hPct,
    BigDecimal change24hPct,
    BigDecimal change1wPct,
    BigDecimal change1mPct,
    BigDecimal marketCapDelta1hUsd,
    BigDecimal marketCapDelta24hUsd,
    BigDecimal marketCapDelta1wUsd,
    BigDecimal marketCapDelta1mUsd
) {
}
