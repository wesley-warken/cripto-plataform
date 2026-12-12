package com.cryptostocks.platform.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cryptostocks.platform.adapter.out.social.BlueskyPublicAdapter;
import com.cryptostocks.platform.adapter.out.social.CoinGeckoTrendingAdapter;
import com.cryptostocks.platform.adapter.out.social.XTwitterDegradedStatusAdapter;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase;
import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort.SocialFeedFetchResult;
import com.cryptostocks.platform.application.service.SocialAggregationService;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.event.SocialCycleCompletedEvent;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@RecordApplicationEvents
@Testcontainers(disabledWithoutDocker = true)
class SocialPersistenceAndDegradationIT {

    private static final DockerImageName TIMESCALE_IMAGE = DockerImageName
        .parse("timescale/timescaledb:2.31.2-pg18")
        .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(TIMESCALE_IMAGE)
        .withDatabaseName("cryptostocks")
        .withUsername("migrator")
        .withPassword("migrator_test_pass");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        ensureAppUserRoleExists();
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "app_user");
        registry.add("spring.datasource.password", () -> "app_user");
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("app.social.initial-delay-ms", () -> "3600000");
        registry.add("app.social.refresh-interval-ms", () -> "3600000");
        registry.add("app.social.x-twitter.status", () -> "UNAVAILABLE_REGIONAL");
    }

    private static void ensureAppUserRoleExists() {
        try (Connection conn = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement st = conn.createStatement()) {
            st.execute("""
                DO $$
                BEGIN
                    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_user') THEN
                        CREATE ROLE app_user LOGIN PASSWORD 'app_user'
                            NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOBYPASSRLS;
                    END IF;
                END
                $$;
                """);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to pre-provision app_user role for Testcontainers IT", ex);
        }
    }

    @Autowired
    private SocialAggregationService socialAggregationService;

    @Autowired
    private QuerySocialUseCase querySocialUseCase;

    @Autowired
    private CoinGeckoTrendingAdapter coinGeckoTrendingAdapter;

    @Autowired
    private SocialSignalJpaRepository signalJpaRepository;

    @Autowired
    private SocialInfluencerJpaRepository influencerJpaRepository;

    @Autowired
    private SocialSourceStatusJpaRepository sourceStatusJpaRepository;

    @MockitoBean
    private SafeHttpClientPort safeHttpClient;

    @BeforeEach
    void setUp() {
        reset(safeHttpClient);
        coinGeckoTrendingAdapter.resetStateForTests();
        influencerJpaRepository.deleteAll();
        signalJpaRepository.deleteAll();
    }

    @Test
    @DisplayName("Persists signals/influencers/statuses, isolates X_TWITTER degradation, caches CoinGecko 60m, preserves stale on outage, and publishes SocialCycleCompletedEvent")
    void shouldPersistSocialCycleIsolateDegradationAndPreserveStale(ApplicationEvents applicationEvents) {
        String bskyPayload = """
            {
              "posts": [
                {
                  "author": {
                    "handle": "cryptoanalyst.bsky.social",
                    "displayName": "<b>Crypto Analyst</b>",
                    "followersCount": 14000
                  },
                  "likeCount": 120,
                  "repostCount": 30,
                  "replyCount": 10,
                  "quoteCount": 5
                }
              ]
            }
            """;
        String coinGeckoPayload = """
            {
              "coins": [
                {
                  "item": {
                    "id": "popcat",
                    "name": "Popcat",
                    "symbol": "POPCAT",
                    "score": 0
                  }
                }
              ]
            }
            """;

        when(safeHttpClient.get(eq(BlueskyPublicAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(200, bskyPayload.getBytes(StandardCharsets.UTF_8), Map.of(), null, null));
        when(safeHttpClient.get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(200, coinGeckoPayload.getBytes(StandardCharsets.UTF_8), Map.of(), null, null));

        // Cycle 1: fresh collection
        var overview1 = socialAggregationService.runAggregationCycle();
        assertThat(overview1.overallStatus()).isEqualTo(DataFreshnessStatus.PARTIAL);
        assertThat(overview1.cadenceMinutes()).isEqualTo(30);

        // Verify X_TWITTER isolated degradation while Bluesky & CoinGecko are OPERATIONAL
        var xStatus = sourceStatusJpaRepository.findById(XTwitterDegradedStatusAdapter.SOURCE_CODE).orElseThrow();
        assertThat(xStatus.isDegraded()).isTrue();
        assertThat(xStatus.getAvailabilityStatus()).isEqualTo(SocialSourceAvailabilityStatus.UNAVAILABLE_REGIONAL);

        var bskyStatus = sourceStatusJpaRepository.findById(BlueskyPublicAdapter.SOURCE_CODE).orElseThrow();
        assertThat(bskyStatus.getAvailabilityStatus()).isEqualTo(SocialSourceAvailabilityStatus.OPERATIONAL);
        assertThat(bskyStatus.isDegraded()).isFalse();

        // Verify persistence of POPCAT signal + sanitized influencer + USD navigation
        var ranking = querySocialUseCase.listRanking("POPCAT", "rankPosition", true, 0, 25);
        assertThat(ranking.pageResult().currency()).isEqualTo(CurrencyCode.USD);
        assertThat(ranking.pageResult().items()).isNotEmpty();
        var popcatItem = ranking.pageResult().items().getFirst();
        assertThat(popcatItem.signal().assetSymbol()).isEqualTo("POPCAT");
        assertThat(popcatItem.signal().trendingRank()).isEqualTo(1);
        assertThat(popcatItem.signal().contributingSources())
            .contains(BlueskyPublicAdapter.SOURCE_CODE, CoinGeckoTrendingAdapter.SOURCE_CODE);
        assertThat(popcatItem.quoteNavigation().resolvedCurrency()).isEqualTo(CurrencyCode.USD);

        var detail = querySocialUseCase.getAssetDetail("POPCAT");
        assertThat(detail.influencers()).isNotEmpty();
        assertThat(detail.influencers().getFirst().displayName()).isEqualTo("Crypto Analyst");
        assertThat(detail.influencers().getFirst().profileUrl()).startsWith("https://");

        // Verify SocialCycleCompletedEvent published
        assertThat(applicationEvents.stream(SocialCycleCompletedEvent.class).toList()).hasSize(1);

        // Cycle 2 immediately within 60 minutes: CoinGecko Trending MUST be served from 60m cache (still only 1 HTTP call total)
        socialAggregationService.runAggregationCycle();
        verify(safeHttpClient, times(1))
            .get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt());

        // Cycle 3: simulate total external outage (with cache cleared) -> stale-while-revalidate preserves prior signals
        coinGeckoTrendingAdapter.resetStateForTests();
        when(safeHttpClient.get(eq(BlueskyPublicAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(503, new byte[0], Map.of(), null, null));
        when(safeHttpClient.get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(503, new byte[0], Map.of(), null, null));

        var outageOverview = socialAggregationService.runAggregationCycle();
        assertThat(outageOverview.overallStatus()).isEqualTo(DataFreshnessStatus.STALE);

        var staleRanking = querySocialUseCase.listRanking("POPCAT", "rankPosition", true, 0, 25);
        assertThat(staleRanking.pageResult().items()).hasSize(1);
        assertThat(staleRanking.pageResult().stale()).isTrue();
        assertThat(staleRanking.pageResult().items().getFirst().signal().stale()).isTrue();
    }

    @Test
    @DisplayName("CoinGeckoTrendingAdapter caps transient retries at max 1 and applies adaptive backoff 60m -> 120m on HTTP 429")
    void shouldEnforceCoinGeckoRetryCapAndAdaptiveBackoffOn429() {
        Instant t0 = Instant.parse("2026-11-26T22:00:00Z");

        // 1. Transient 5xx -> at most 2 HTTP calls (1 initial + 1 retry)
        when(safeHttpClient.get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(503, new byte[0], Map.of(), null, null));

        SocialFeedFetchResult degraded = coinGeckoTrendingAdapter.fetchSnapshot(t0);
        assertThat(degraded.status().availabilityStatus()).isEqualTo(SocialSourceAvailabilityStatus.DEGRADED);
        assertThat(degraded.status().degraded()).isTrue();
        verify(safeHttpClient, times(2))
            .get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt());

        // 2. HTTP 429 -> ZERO retries (only 1 call), adaptive backoff jumps 60m -> 120m
        reset(safeHttpClient);
        coinGeckoTrendingAdapter.resetStateForTests();
        when(safeHttpClient.get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt()))
            .thenReturn(new HttpResponsePayload(429, new byte[0], Map.of("Retry-After", "60"), null, null));

        SocialFeedFetchResult rateLimited = coinGeckoTrendingAdapter.fetchSnapshot(t0);
        assertThat(rateLimited.status().availabilityStatus()).isEqualTo(SocialSourceAvailabilityStatus.RATE_LIMITED);
        assertThat(rateLimited.status().degraded()).isTrue();
        assertThat(coinGeckoTrendingAdapter.currentEffectiveTtl()).isEqualTo(Duration.ofMinutes(120));
        assertThat(rateLimited.status().nextRetryAt()).isEqualTo(t0.plus(Duration.ofMinutes(120)));
        verify(safeHttpClient, times(1))
            .get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt());

        // 3. Subsequent call 90 minutes later (still inside 120m adaptive backoff) -> ZERO HTTP calls
        SocialFeedFetchResult stillBackedOff = coinGeckoTrendingAdapter.fetchSnapshot(t0.plus(Duration.ofMinutes(90)));
        assertThat(stillBackedOff.status().availabilityStatus()).isEqualTo(SocialSourceAvailabilityStatus.RATE_LIMITED);
        verify(safeHttpClient, times(1))
            .get(eq(CoinGeckoTrendingAdapter.SOURCE_CODE), any(), anyMap(), any(), anyInt());
    }
}
