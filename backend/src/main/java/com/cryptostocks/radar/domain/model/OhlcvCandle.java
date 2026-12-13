package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.api.RadarTimeframe;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record OhlcvCandle(
    String symbol,
    RadarTimeframe timeframe,
    Instant openTime,
    Instant closeTime,
    BigDecimal openPrice,
    BigDecimal highPrice,
    BigDecimal lowPrice,
    BigDecimal closePrice,
    BigDecimal volumeBase,
    BigDecimal volumeQuoteUsd,
    boolean closed,
    String source,
    Instant ingestedAt
) {
    public OhlcvCandle {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(timeframe, "timeframe must not be null");
        Objects.requireNonNull(openTime, "openTime must not be null");
        Objects.requireNonNull(closeTime, "closeTime must not be null");
        Objects.requireNonNull(openPrice, "openPrice must not be null");
        Objects.requireNonNull(highPrice, "highPrice must not be null");
        Objects.requireNonNull(lowPrice, "lowPrice must not be null");
        Objects.requireNonNull(closePrice, "closePrice must not be null");
        Objects.requireNonNull(volumeBase, "volumeBase must not be null");
        Objects.requireNonNull(volumeQuoteUsd, "volumeQuoteUsd must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(ingestedAt, "ingestedAt must not be null");
        if (highPrice.compareTo(lowPrice) < 0) {
            throw new IllegalArgumentException("highPrice must be >= lowPrice");
        }
        if (highPrice.compareTo(openPrice) < 0 || highPrice.compareTo(closePrice) < 0) {
            throw new IllegalArgumentException("highPrice must be >= openPrice and closePrice");
        }
        if (lowPrice.compareTo(openPrice) > 0 || lowPrice.compareTo(closePrice) > 0) {
            throw new IllegalArgumentException("lowPrice must be <= openPrice and closePrice");
        }
    }
}
