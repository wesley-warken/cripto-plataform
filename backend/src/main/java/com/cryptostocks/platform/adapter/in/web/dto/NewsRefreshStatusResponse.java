package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsRefreshOutcome;
import java.time.Instant;

public record NewsRefreshStatusResponse(
    boolean refreshed,
    int newlyIngestedCount,
    Instant asOf,
    boolean stale,
    String messagePtBr
) {
    public static NewsRefreshStatusResponse from(NewsRefreshOutcome outcome) {
        return new NewsRefreshStatusResponse(
            outcome.refreshed(),
            outcome.newlyIngestedCount(),
            outcome.asOf(),
            outcome.stale(),
            outcome.messagePtBr()
        );
    }
}
