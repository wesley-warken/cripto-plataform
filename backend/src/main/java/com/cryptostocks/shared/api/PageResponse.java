package com.cryptostocks.shared.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.PageResult;
import java.time.Instant;
import java.util.List;

public record PageResponse<T>(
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
    public PageResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static <T> PageResponse<T> from(PageResult<T> result) {
        return new PageResponse<>(
            result.items(),
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages(),
            result.asOf(),
            result.stale(),
            result.dataStatus(),
            result.currency()
        );
    }
}
