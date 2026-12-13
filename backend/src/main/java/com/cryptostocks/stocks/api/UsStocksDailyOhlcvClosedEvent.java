package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.time.LocalDate;

public record UsStocksDailyOhlcvClosedEvent(
    LocalDate tradingDate,
    int top200SyncedCount,
    Instant completedAtUtc
) {
}
