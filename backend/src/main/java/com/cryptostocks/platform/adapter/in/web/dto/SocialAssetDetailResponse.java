package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialAssetDetailView;
import java.util.List;

public record SocialAssetDetailResponse(
    SocialSignalSummary signal,
    List<SocialInfluencerItem> influencers,
    List<SocialSourceStatusItem> sourceStatuses,
    String nonAdvisoryNotice
) {
    public static SocialAssetDetailResponse from(SocialAssetDetailView view) {
        return new SocialAssetDetailResponse(
            SocialSignalSummary.from(view.signal()),
            view.influencers().stream().map(SocialInfluencerItem::from).toList(),
            view.sourceStatuses().stream().map(SocialSourceStatusItem::from).toList(),
            view.nonAdvisoryNotice()
        );
    }
}
