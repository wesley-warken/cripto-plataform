package com.cryptostocks.stocks.api;

import java.math.BigDecimal;
import java.time.LocalDate;

public record StockDailyOhlcvDto(
    String ticker,
    LocalDate tradeDate,
    BigDecimal open,
    BigDecimal high,
    BigDecimal low,
    BigDecimal close,
    BigDecimal adjustedClose,
    BigDecimal volume
) {
}
