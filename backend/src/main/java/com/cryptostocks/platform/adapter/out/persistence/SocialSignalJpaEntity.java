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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pl_social_signal")
public class SocialSignalJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "asset_symbol", nullable = false, unique = true, length = 24)
    private String assetSymbol;

    @Column(name = "asset_name", nullable = false, length = 120)
    private String assetName;

    @Column(name = "rank_position", nullable = false)
    private int rankPosition;

    @Column(name = "mention_count", nullable = false)
    private int mentionCount;

    @Column(name = "interaction_count", nullable = false)
    private long interactionCount;

    @Column(name = "engagement_score", nullable = false, precision = 10, scale = 4)
    private BigDecimal engagementScore;

    @Column(name = "activity_delta_pct", precision = 10, scale = 4)
    private BigDecimal activityDeltaPct;

    @Column(name = "trending_rank")
    private Integer trendingRank;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "contributing_sources", nullable = false, columnDefinition = "text[]")
    private String[] contributingSources;

    @Column(name = "snapshot_at", nullable = false)
    private Instant snapshotAt;

    @Column(name = "stale", nullable = false)
    private boolean stale;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SocialSignalJpaEntity() {
    }

    public SocialSignalJpaEntity(
        String assetSymbol,
        String assetName,
        int rankPosition,
        int mentionCount,
        long interactionCount,
        BigDecimal engagementScore,
        BigDecimal activityDeltaPct,
        Integer trendingRank,
        String[] contributingSources,
        Instant snapshotAt,
        boolean stale,
        Instant updatedAt
    ) {
        this.assetSymbol = assetSymbol;
        this.assetName = assetName;
        this.rankPosition = rankPosition;
        this.mentionCount = mentionCount;
        this.interactionCount = interactionCount;
        this.engagementScore = engagementScore;
        this.activityDeltaPct = activityDeltaPct;
        this.trendingRank = trendingRank;
        this.contributingSources = contributingSources;
        this.snapshotAt = snapshotAt;
        this.stale = stale;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(
        String assetName,
        int rankPosition,
        int mentionCount,
        long interactionCount,
        BigDecimal engagementScore,
        BigDecimal activityDeltaPct,
        Integer trendingRank,
        String[] contributingSources,
        Instant snapshotAt,
        boolean stale,
        Instant updatedAt
    ) {
        this.assetName = assetName;
        this.rankPosition = rankPosition;
        this.mentionCount = mentionCount;
        this.interactionCount = interactionCount;
        this.engagementScore = engagementScore;
        this.activityDeltaPct = activityDeltaPct;
        this.trendingRank = trendingRank;
        this.contributingSources = contributingSources;
        this.snapshotAt = snapshotAt;
        this.stale = stale;
        this.updatedAt = updatedAt;
    }

    public void markStale(Instant updatedAt) {
        this.stale = true;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getAssetSymbol() { return assetSymbol; }
    public String getAssetName() { return assetName; }
    public int getRankPosition() { return rankPosition; }
    public int getMentionCount() { return mentionCount; }
    public long getInteractionCount() { return interactionCount; }
    public BigDecimal getEngagementScore() { return engagementScore; }
    public BigDecimal getActivityDeltaPct() { return activityDeltaPct; }
    public Integer getTrendingRank() { return trendingRank; }
    public String[] getContributingSources() { return contributingSources; }
    public Instant getSnapshotAt() { return snapshotAt; }
    public boolean isStale() { return stale; }
    public Instant getUpdatedAt() { return updatedAt; }
}
