package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialSignalWithNavigation;
import com.cryptostocks.platform.domain.social.SocialSignal;
import java.time.Instant;
import java.util.List;

public record SocialSignalSummary(
    String assetSymbol,
    String assetName,
    int rankPosition,
    int mentionCount,
    long interactionCount,
    String engagementScore,
    String activityDeltaPct,
    Integer trendingRank,
    List<String> contributingSources,
    QuoteNavigationTarget quoteNavigation,
    Instant snapshotAt,
    boolean stale
) {
    public static SocialSignalSummary from(SocialSignalWithNavigation view) {
        SocialSignal signal = view.signal();
        return new SocialSignalSummary(
            signal.assetSymbol(),
            signal.assetName(),
            signal.rankPosition(),
            signal.mentionCount(),
            signal.interactionCount(),
            signal.engagementScore().toPlainString(),
            signal.activityDeltaPct() != null ? signal.activityDeltaPct().toPlainString() : null,
            signal.trendingRank(),
            signal.contributingSources(),
            QuoteNavigationTarget.from(view.quoteNavigation()),
            signal.snapshotAt(),
            signal.stale()
        );
    }
}
