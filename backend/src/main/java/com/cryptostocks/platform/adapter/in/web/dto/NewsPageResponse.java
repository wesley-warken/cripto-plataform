package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.EnrichedNewsItem;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsFeedPage;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.PageResult;
import java.time.Instant;
import java.util.List;

public record NewsPageResponse(
    List<NewsItemResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant asOf,
    boolean stale,
    DataFreshnessStatus dataStatus,
    String staleNoticePtBr,
    CurrencyCode currency,
    String nonAdvisoryNotice
) {
    public static NewsPageResponse from(NewsFeedPage feedPage) {
        PageResult<EnrichedNewsItem> result = feedPage.pageResult();
        List<NewsItemResponse> items = result.items().stream()
            .map(NewsItemResponse::from)
            .toList();
        return new NewsPageResponse(
            items,
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages(),
            result.asOf(),
            result.stale(),
            result.dataStatus(),
            feedPage.staleNoticePtBr(),
            result.currency(),
            feedPage.nonAdvisoryNotice()
        );
    }
}
