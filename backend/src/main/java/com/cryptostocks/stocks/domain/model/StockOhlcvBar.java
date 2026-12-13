package com.cryptostocks.stocks.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public record StockOhlcvBar(
    String ticker,
    Instant bucketTime,
    LocalDate tradeDate,
    BigDecimal openPrice,
    BigDecimal highPrice,
    BigDecimal lowPrice,
    BigDecimal closePrice,
    BigDecimal adjustedClose,
    BigDecimal volume
) {
    public StockOhlcvBar {
        Objects.requireNonNull(ticker, "ticker must not be null");
        Objects.requireNonNull(bucketTime, "bucketTime must not be null");
        Objects.requireNonNull(tradeDate, "tradeDate must not be null");
        Objects.requireNonNull(openPrice, "openPrice must not be null");
        Objects.requireNonNull(highPrice, "highPrice must not be null");
        Objects.requireNonNull(lowPrice, "lowPrice must not be null");
        Objects.requireNonNull(closePrice, "closePrice must not be null");
        Objects.requireNonNull(adjustedClose, "adjustedClose must not be null");
        Objects.requireNonNull(volume, "volume must not be null");
    }
}
