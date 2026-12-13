package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.util.List;

public record UsStocksUniverseSnapshotDto(
    List<UsStockBubbleItemDto> items,
    UsMarketSessionStatusDto sessionStatus,
    Instant lastRegularCloseAtUtc,
    Instant asOfUtc,
    boolean stale
) {
    public UsStocksUniverseSnapshotDto {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
