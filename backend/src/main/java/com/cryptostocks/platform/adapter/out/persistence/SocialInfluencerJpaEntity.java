package com.cryptostocks.platform.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pl_social_influencer")
public class SocialInfluencerJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "signal_id", nullable = false)
    private UUID signalId;

    @Column(name = "asset_symbol", nullable = false, length = 24)
    private String assetSymbol;

    @Column(name = "source_network", nullable = false, length = 32)
    private String sourceNetwork;

    @Column(name = "profile_handle", nullable = false, length = 120)
    private String profileHandle;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Column(name = "profile_url", nullable = false, length = 500)
    private String profileUrl;

    @Column(name = "follower_count", nullable = false)
    private long followerCount;

    @Column(name = "interaction_total", nullable = false)
    private long interactionTotal;

    @Column(name = "mention_count", nullable = false)
    private int mentionCount;

    @Column(name = "relevance_score", nullable = false, precision = 10, scale = 4)
    private BigDecimal relevanceScore;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    protected SocialInfluencerJpaEntity() {
    }

    public SocialInfluencerJpaEntity(
        UUID signalId,
        String assetSymbol,
        String sourceNetwork,
        String profileHandle,
        String displayName,
        String profileUrl,
        long followerCount,
        long interactionTotal,
        int mentionCount,
        BigDecimal relevanceScore,
        Instant capturedAt
    ) {
        this.signalId = signalId;
        this.assetSymbol = assetSymbol;
        this.sourceNetwork = sourceNetwork;
        this.profileHandle = profileHandle;
        this.displayName = displayName;
        this.profileUrl = profileUrl;
        this.followerCount = followerCount;
        this.interactionTotal = interactionTotal;
        this.mentionCount = mentionCount;
        this.relevanceScore = relevanceScore;
        this.capturedAt = capturedAt;
    }

    public UUID getId() { return id; }
    public UUID getSignalId() { return signalId; }
    public String getAssetSymbol() { return assetSymbol; }
    public String getSourceNetwork() { return sourceNetwork; }
    public String getProfileHandle() { return profileHandle; }
    public String getDisplayName() { return displayName; }
    public String getProfileUrl() { return profileUrl; }
    public long getFollowerCount() { return followerCount; }
    public long getInteractionTotal() { return interactionTotal; }
    public int getMentionCount() { return mentionCount; }
    public BigDecimal getRelevanceScore() { return relevanceScore; }
    public Instant getCapturedAt() { return capturedAt; }
}
