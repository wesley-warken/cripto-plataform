package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public interface SocialFeedProviderPort {

    String sourceCode();

    String displayName();

    SocialSourceTier sourceTier();

    /**
     * Fetches current social signals from this external source.
     * MUST be called strictly OUTSIDE any @Transactional boundary.
     */
    SocialFeedFetchResult fetchSnapshot(Instant now);

    record RawInfluencerProfile(
        String profileHandle,
        String displayName,
        String profileUrl,
        long followerCount,
        long interactionTotal,
        int mentionCount
    ) {}

    record RawAssetSocialMetrics(
        String assetSymbol,
        String assetName,
        int mentionCount,
        long interactionCount,
        Integer trendingRank,
        List<RawInfluencerProfile> influencers
    ) {
        public RawAssetSocialMetrics {
            influencers = influencers == null ? List.of() : List.copyOf(influencers);
        }
    }

    record SocialFeedFetchResult(
        SocialSourceStatus status,
        List<RawAssetSocialMetrics> metrics
    ) {
        public SocialFeedFetchResult {
            Objects.requireNonNull(status, "status must not be null");
            metrics = metrics == null ? List.of() : List.copyOf(metrics);
        }
    }
}
