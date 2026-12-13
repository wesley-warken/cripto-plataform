package com.cryptostocks.radar.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record RadarAsset(
    String symbol,
    String name,
    String coingeckoId,
    String binanceSymbol,
    boolean isStablecoin,
    int marketCapRank,
    BigDecimal marketCapUsd,
    BigDecimal currentPriceUsd,
    BigDecimal volume24hUsd,
    BigDecimal priceChangePct24h,
    int priceDecimalPlaces,
    boolean inTop250,
    String quoteSource,
    Instant quoteAsOf,
    Instant updatedAt
) {
    public RadarAsset {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(marketCapUsd, "marketCapUsd must not be null");
        Objects.requireNonNull(currentPriceUsd, "currentPriceUsd must not be null");
        Objects.requireNonNull(volume24hUsd, "volume24hUsd must not be null");
        Objects.requireNonNull(quoteSource, "quoteSource must not be null");
        Objects.requireNonNull(quoteAsOf, "quoteAsOf must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (marketCapRank < 1) {
            throw new IllegalArgumentException("marketCapRank must be >= 1");
        }
        if (priceDecimalPlaces < 2 || priceDecimalPlaces > 8) {
            throw new IllegalArgumentException("priceDecimalPlaces must be between 2 and 8");
        }
    }
}
