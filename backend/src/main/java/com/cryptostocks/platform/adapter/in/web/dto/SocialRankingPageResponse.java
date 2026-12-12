package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialRankingView;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import java.time.Instant;
import java.util.List;

public record SocialRankingPageResponse(
    List<SocialSignalSummary> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant asOf,
    boolean stale,
    DataFreshnessStatus dataStatus,
    CurrencyCode currency,
    List<SocialSourceStatusItem> sourceStatuses,
    String nonAdvisoryNotice
) {
    public static SocialRankingPageResponse from(SocialRankingView view) {
        var pageResult = view.pageResult();
        return new SocialRankingPageResponse(
            pageResult.items().stream().map(SocialSignalSummary::from).toList(),
            pageResult.page(),
            pageResult.size(),
            pageResult.totalElements(),
            pageResult.totalPages(),
            pageResult.asOf(),
            pageResult.stale(),
            pageResult.dataStatus(),
            pageResult.currency(),
            view.sourceStatuses().stream().map(SocialSourceStatusItem::from).toList(),
            view.nonAdvisoryNotice()
        );
    }
}
