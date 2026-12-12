package com.cryptostocks.platform.domain.social;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record SocialSignal(
    UUID id,
    String assetSymbol,
    String assetName,
    int rankPosition,
    int mentionCount,
    long interactionCount,
    BigDecimal engagementScore,
    BigDecimal activityDeltaPct,
    Integer trendingRank,
    List<String> contributingSources,
    Instant snapshotAt,
    boolean stale,
    Instant updatedAt
) {
    public SocialSignal {
        Objects.requireNonNull(assetSymbol, "assetSymbol must not be null");
        assetSymbol = assetSymbol.trim().toUpperCase(Locale.ROOT);
        if (assetSymbol.isBlank() || assetSymbol.length() > 24) {
            throw new IllegalArgumentException("assetSymbol must be 1..24 chars");
        }
        Objects.requireNonNull(assetName, "assetName must not be null");
        if (assetName.isBlank() || assetName.length() > 120) {
            throw new IllegalArgumentException("assetName must be 1..120 chars");
        }
        if (rankPosition < 1) {
            throw new IllegalArgumentException("rankPosition must be >= 1");
        }
        if (mentionCount < 0) {
            throw new IllegalArgumentException("mentionCount must be >= 0");
        }
        if (interactionCount < 0) {
            throw new IllegalArgumentException("interactionCount must be >= 0");
        }
        Objects.requireNonNull(engagementScore, "engagementScore must not be null");
        if (engagementScore.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("engagementScore must be >= 0");
        }
        engagementScore = engagementScore.setScale(4, RoundingMode.HALF_EVEN);
        if (activityDeltaPct != null) {
            activityDeltaPct = activityDeltaPct.setScale(4, RoundingMode.HALF_EVEN);
        }
        if (trendingRank != null && trendingRank < 1) {
            throw new IllegalArgumentException("trendingRank must be null or >= 1");
        }
        Objects.requireNonNull(contributingSources, "contributingSources must not be null");
        contributingSources = List.copyOf(contributingSources);
        Objects.requireNonNull(snapshotAt, "snapshotAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public SocialSignal withRankPosition(int newRankPosition) {
        return new SocialSignal(
            id,
            assetSymbol,
            assetName,
            newRankPosition,
            mentionCount,
            interactionCount,
            engagementScore,
            activityDeltaPct,
            trendingRank,
            contributingSources,
            snapshotAt,
            stale,
            updatedAt
        );
    }
}
