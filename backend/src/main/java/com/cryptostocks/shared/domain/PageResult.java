package com.cryptostocks.shared.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record PageResult<T>(
    List<T> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant asOf,
    boolean stale,
    DataFreshnessStatus dataStatus,
    CurrencyCode currency
) {
    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be >= 1");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must be >= 0");
        }
        if (totalPages < 0) {
            throw new IllegalArgumentException("totalPages must be >= 0");
        }
        Objects.requireNonNull(asOf, "asOf must not be null");
        Objects.requireNonNull(dataStatus, "dataStatus must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
    }
}
