package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.time.LocalDate;

public record UsMarketSessionStatusDto(
    boolean tradingDay,
    String sessionState,
    String holidayName,
    LocalDate currentOrLastTradingDate,
    LocalDate previousCompletedTradingDate,
    LocalDate nextTradingDate,
    Instant currentSessionOpenUtc,
    Instant currentSessionCloseUtc,
    Instant nextRegularOpenUtc,
    Instant nextRegularCloseUtc
) {
}
