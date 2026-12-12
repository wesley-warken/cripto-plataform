package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.social.SocialInfluencer;

public record SocialInfluencerItem(
    String sourceNetwork,
    String profileHandle,
    String displayName,
    String profileUrl,
    long followerCount,
    long interactionTotal,
    int mentionCount,
    String relevanceScore,
    boolean externalLink
) {
    public static SocialInfluencerItem from(SocialInfluencer influencer) {
        return new SocialInfluencerItem(
            influencer.sourceNetwork(),
            influencer.profileHandle(),
            influencer.displayName(),
            influencer.profileUrl(),
            influencer.followerCount(),
            influencer.interactionTotal(),
            influencer.mentionCount(),
            influencer.relevanceScore().toPlainString(),
            true
        );
    }
}
