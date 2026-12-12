package com.cryptostocks.shared.event;

import java.time.Instant;

public record NewsCycleCompletedEvent(
    int ingestedItemsCount,
    int totalCatalogSize,
    Instant fetchedAt
) {}
