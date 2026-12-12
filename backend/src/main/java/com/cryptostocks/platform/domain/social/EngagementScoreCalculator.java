package com.cryptostocks.platform.domain.social;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure deterministic domain calculator for community engagement scores, influencer relevance,
 * activity delta percentages, and tie-broken ranking using BigDecimal (NUMERIC(10,4), zero double/float).
 */
public final class EngagementScoreCalculator {

    public static final int SCORE_SCALE = 4;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_EVEN;

    private static final BigDecimal MENTION_WEIGHT = new BigDecimal("10");
    private static final BigDecimal INTERACTION_WEIGHT = new BigDecimal("0.25");
    private static final BigDecimal TRENDING_STEP_WEIGHT = new BigDecimal("15");
    private static final int MAX_TRENDING_BOOST_RANK = 20;

    private static final BigDecimal FOLLOWER_DIVISOR = new BigDecimal("1000");
    private static final BigDecimal FOLLOWER_WEIGHT = new BigDecimal("2.5");
    private static final BigDecimal INFLUENCER_INTERACTION_WEIGHT = new BigDecimal("0.5");
    private static final BigDecimal INFLUENCER_MENTION_WEIGHT = new BigDecimal("5");

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_NUMERIC_10_4 = new BigDecimal("999999.9999");
    private static final BigDecimal MIN_DELTA_10_4 = new BigDecimal("-999999.9999");

    private static final Comparator<SocialSignal> RANKING_COMPARATOR = Comparator
        .comparing(SocialSignal::engagementScore, Comparator.reverseOrder())
        .thenComparing(SocialSignal::interactionCount, Comparator.reverseOrder())
        .thenComparing(SocialSignal::mentionCount, Comparator.reverseOrder())
        .thenComparing(
            SocialSignal::trendingRank,
            Comparator.nullsLast(Comparator.naturalOrder())
        )
        .thenComparing(SocialSignal::assetSymbol, Comparator.naturalOrder());

    private EngagementScoreCalculator() {
    }

    public static BigDecimal calculateEngagementScore(
        int mentionCount,
        long interactionCount,
        Integer trendingRank
    ) {
        if (mentionCount < 0) {
            throw new IllegalArgumentException("mentionCount must be >= 0");
        }
        if (interactionCount < 0) {
            throw new IllegalArgumentException("interactionCount must be >= 0");
        }
        if (trendingRank != null && trendingRank < 1) {
            throw new IllegalArgumentException("trendingRank must be null or >= 1");
        }

        BigDecimal mentionPart = BigDecimal.valueOf(mentionCount).multiply(MENTION_WEIGHT);
        BigDecimal interactionPart = BigDecimal.valueOf(interactionCount).multiply(INTERACTION_WEIGHT);
        BigDecimal trendingPart = BigDecimal.ZERO;
        if (trendingRank != null && trendingRank <= MAX_TRENDING_BOOST_RANK) {
            int bonusMultiplier = (MAX_TRENDING_BOOST_RANK + 1) - trendingRank;
            trendingPart = BigDecimal.valueOf(bonusMultiplier).multiply(TRENDING_STEP_WEIGHT);
        }

        BigDecimal total = mentionPart.add(interactionPart).add(trendingPart)
            .setScale(SCORE_SCALE, ROUNDING_MODE);
        return clamp(total, BigDecimal.ZERO.setScale(SCORE_SCALE, ROUNDING_MODE), MAX_NUMERIC_10_4);
    }

    public static BigDecimal calculateActivityDeltaPct(
        BigDecimal previousScore,
        BigDecimal currentScore
    ) {
        Objects.requireNonNull(currentScore, "currentScore must not be null");
        if (previousScore == null || previousScore.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        BigDecimal diff = currentScore.subtract(previousScore);
        BigDecimal pct = diff.multiply(HUNDRED).divide(previousScore, SCORE_SCALE, ROUNDING_MODE);
        return clamp(pct, MIN_DELTA_10_4, MAX_NUMERIC_10_4);
    }

    public static BigDecimal calculateRelevanceScore(
        long followerCount,
        long interactionTotal,
        int mentionCount
    ) {
        if (followerCount < 0) {
            throw new IllegalArgumentException("followerCount must be >= 0");
        }
        if (interactionTotal < 0) {
            throw new IllegalArgumentException("interactionTotal must be >= 0");
        }
        if (mentionCount < 1) {
            throw new IllegalArgumentException("mentionCount must be >= 1");
        }

        BigDecimal followerPart = BigDecimal.valueOf(followerCount)
            .divide(FOLLOWER_DIVISOR, 6, ROUNDING_MODE)
            .multiply(FOLLOWER_WEIGHT);
        BigDecimal interactionPart = BigDecimal.valueOf(interactionTotal)
            .multiply(INFLUENCER_INTERACTION_WEIGHT);
        BigDecimal mentionPart = BigDecimal.valueOf(mentionCount)
            .multiply(INFLUENCER_MENTION_WEIGHT);

        BigDecimal total = followerPart.add(interactionPart).add(mentionPart)
            .setScale(SCORE_SCALE, ROUNDING_MODE);
        return clamp(total, BigDecimal.ZERO.setScale(SCORE_SCALE, ROUNDING_MODE), MAX_NUMERIC_10_4);
    }

    public static List<SocialSignal> assignDeterministicRanks(List<SocialSignal> signals) {
        Objects.requireNonNull(signals, "signals must not be null");
        if (signals.isEmpty()) {
            return List.of();
        }
        List<SocialSignal> sorted = new ArrayList<>(signals);
        sorted.sort(RANKING_COMPARATOR);

        List<SocialSignal> ranked = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            ranked.add(sorted.get(i).withRankPosition(i + 1));
        }
        return List.copyOf(ranked);
    }

    private static BigDecimal clamp(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value.compareTo(min) < 0) {
            return min;
        }
        if (value.compareTo(max) > 0) {
            return max;
        }
        return value;
    }
}
