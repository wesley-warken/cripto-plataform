package com.cryptostocks.platform.domain.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EngagementScoreCalculatorTest {

    private static final Instant NOW = Instant.parse("2026-11-26T20:00:00Z");

    @Test
    @DisplayName("Calculates deterministic engagementScore in BigDecimal NUMERIC(10,4) with trending bonus")
    void shouldCalculateDeterministicEngagementScore() {
        // 15 mentions * 10 = 150.0000
        // 420 interactions * 0.25 = 105.0000
        // trendingRank 1 => (21 - 1) * 15 = 300.0000
        // total = 555.0000
        BigDecimal score = EngagementScoreCalculator.calculateEngagementScore(15, 420L, 1);

        assertThat(score).isEqualByComparingTo("555.0000");
        assertThat(score.scale()).isEqualTo(4);
        assertThat(score.toPlainString()).isEqualTo("555.0000");

        // Without trending rank
        BigDecimal noTrend = EngagementScoreCalculator.calculateEngagementScore(12, 101L, null);
        // 120 + 25.25 = 145.2500
        assertThat(noTrend).isEqualByComparingTo("145.2500");
        assertThat(noTrend.toPlainString()).isEqualTo("145.2500");

        // Trending rank beyond 20 adds zero bonus
        BigDecimal deepTrend = EngagementScoreCalculator.calculateEngagementScore(1, 0L, 25);
        assertThat(deepTrend).isEqualByComparingTo("10.0000");

        // Extreme values clamp cleanly to NUMERIC(10,4) max
        BigDecimal clamped = EngagementScoreCalculator.calculateEngagementScore(500_000, 9_000_000L, 1);
        assertThat(clamped).isEqualByComparingTo("999999.9999");
    }

    @Test
    @DisplayName("Calculates activityDeltaPct deterministically using HALF_EVEN and returns null without baseline")
    void shouldCalculateActivityDeltaPct() {
        assertThat(EngagementScoreCalculator.calculateActivityDeltaPct(null, new BigDecimal("100.0000")))
            .isNull();
        assertThat(EngagementScoreCalculator.calculateActivityDeltaPct(BigDecimal.ZERO, new BigDecimal("100.0000")))
            .isNull();

        BigDecimal positive = EngagementScoreCalculator.calculateActivityDeltaPct(
            new BigDecimal("200.0000"),
            new BigDecimal("250.0000")
        );
        assertThat(positive).isEqualByComparingTo("25.0000");
        assertThat(positive.toPlainString()).isEqualTo("25.0000");

        BigDecimal negative = EngagementScoreCalculator.calculateActivityDeltaPct(
            new BigDecimal("300.0000"),
            new BigDecimal("200.0000")
        );
        assertThat(negative).isEqualByComparingTo("-33.3333");
    }

    @Test
    @DisplayName("Calculates influencer relevanceScore in BigDecimal NUMERIC(10,4)")
    void shouldCalculateInfluencerRelevanceScore() {
        // 12000 / 1000 * 2.5 = 30.0000; 150 * 0.5 = 75.0000; 3 * 5 = 15.0000 => 120.0000
        BigDecimal relevance = EngagementScoreCalculator.calculateRelevanceScore(12_000L, 150L, 3);
        assertThat(relevance).isEqualByComparingTo("120.0000");
        assertThat(relevance.scale()).isEqualTo(4);
    }

    @Test
    @DisplayName("Assigns deterministic ranks with explicit tie-breakers (score, interactions, mentions, trending, symbol)")
    void shouldAssignDeterministicRanksWithTieBreakers() {
        SocialSignal doge = signal("DOGE", "Dogecoin", 10, 400L, "200.0000", 3);
        SocialSignal sui = signal("SUI", "Sui", 10, 400L, "200.0000", 2);
        SocialSignal popcat = signal("POPCAT", "Popcat", 10, 400L, "200.0000", 2);
        SocialSignal btc = signal("BTC", "Bitcoin", 20, 900L, "500.0000", 1);
        SocialSignal pepe = signal("PEPE", "Pepe", 12, 400L, "200.0000", 5);

        List<SocialSignal> ranked = EngagementScoreCalculator.assignDeterministicRanks(
            List.of(doge, sui, popcat, btc, pepe)
        );

        assertThat(ranked).extracting(SocialSignal::assetSymbol)
            .containsExactly("BTC", "PEPE", "POPCAT", "SUI", "DOGE");
        assertThat(ranked).extracting(SocialSignal::rankPosition)
            .containsExactly(1, 2, 3, 4, 5);
    }

    @Test
    @DisplayName("Rejects invalid negative counts or non-positive trending ranks")
    void shouldRejectInvalidInputs() {
        assertThatThrownBy(() -> EngagementScoreCalculator.calculateEngagementScore(-1, 0L, null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EngagementScoreCalculator.calculateEngagementScore(0, -1L, null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EngagementScoreCalculator.calculateEngagementScore(0, 0L, 0))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EngagementScoreCalculator.calculateRelevanceScore(0L, 0L, 0))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Domain social classes contain ZERO double or float fields or method signatures")
    void shouldContainZeroDoubleOrFloatInSocialDomain() {
        List<Class<?>> domainClasses = List.of(
            EngagementScoreCalculator.class,
            SocialSignal.class,
            SocialInfluencer.class,
            SocialSourceStatus.class,
            SocialSourceTier.class,
            SocialSourceAvailabilityStatus.class
        );

        for (Class<?> clazz : domainClasses) {
            for (Field field : clazz.getDeclaredFields()) {
                assertThat(field.getType())
                    .as("Field %s.%s must not be binary floating point", clazz.getSimpleName(), field.getName())
                    .isNotIn(double.class, Double.class, float.class, Float.class);
            }
            for (Method method : clazz.getDeclaredMethods()) {
                assertThat(method.getReturnType())
                    .as("Return type of %s.%s must not be binary floating point", clazz.getSimpleName(), method.getName())
                    .isNotIn(double.class, Double.class, float.class, Float.class);
                for (Class<?> paramType : method.getParameterTypes()) {
                    assertThat(paramType)
                        .as("Parameter of %s.%s must not be binary floating point", clazz.getSimpleName(), method.getName())
                        .isNotIn(double.class, Double.class, float.class, Float.class);
                }
            }
        }
    }

    private SocialSignal signal(
        String symbol,
        String name,
        int mentions,
        long interactions,
        String score,
        Integer trendingRank
    ) {
        return new SocialSignal(
            null,
            symbol,
            name,
            1,
            mentions,
            interactions,
            new BigDecimal(score),
            null,
            trendingRank,
            List.of("BLUESKY_PUBLIC"),
            NOW,
            false,
            NOW
        );
    }
}
