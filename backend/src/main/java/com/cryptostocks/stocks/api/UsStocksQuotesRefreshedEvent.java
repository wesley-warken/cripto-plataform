package com.cryptostocks.stocks.api;

import java.time.Instant;

public record UsStocksQuotesRefreshedEvent(
    Instant cycleTimestampUtc,
    int updatedTickersCount,
    boolean degraded,
    String primaryProvider
) {
}
