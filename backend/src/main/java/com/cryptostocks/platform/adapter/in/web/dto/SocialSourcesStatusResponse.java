package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialSourcesOverview;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import java.time.Instant;
import java.util.List;

public record SocialSourcesStatusResponse(
    DataFreshnessStatus overallStatus,
    int cadenceMinutes,
    List<SocialSourceStatusItem> sources,
    Instant evaluatedAt
) {
    public static SocialSourcesStatusResponse from(SocialSourcesOverview overview) {
        return new SocialSourcesStatusResponse(
            overview.overallStatus(),
            overview.cadenceMinutes(),
            overview.sources().stream().map(SocialSourceStatusItem::from).toList(),
            overview.evaluatedAt()
        );
    }
}
