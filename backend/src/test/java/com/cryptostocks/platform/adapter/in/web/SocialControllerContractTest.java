package com.cryptostocks.platform.adapter.in.web;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialAssetDetailView;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialRankingView;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialSignalWithNavigation;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase.SocialSourcesOverview;
import com.cryptostocks.platform.application.service.SocialAggregationService;
import com.cryptostocks.platform.domain.social.SocialInfluencer;
import com.cryptostocks.platform.domain.social.SocialSignal;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.adapter.web.SortWhitelistResolver;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = SocialController.class)
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class,
    SortWhitelistResolver.class
})
@TestPropertySource(properties = {
    "app.security.cors.allowed-origins=http://localhost:5173",
    "app.security.rate-limit.enabled=true",
    "app.security.rate-limit.ai-per-minute=3",
    "app.security.rate-limit.ai-per-hour=15"
})
class SocialControllerContractTest {

    private static final Instant SNAPSHOT_AT = Instant.parse("2026-11-26T21:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @MockitoBean
    private QuerySocialUseCase querySocialUseCase;

    @BeforeEach
    void resetRateLimiters() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("GET /api/v1/social/ranking returns ranking with DecimalString scores, USD quoteNavigation (zero BRL redirect), and degraded X/Twitter status")
    void shouldListSocialRankingWithUsdNavigation() throws Exception {
        SocialSignal popcat = new SocialSignal(
            UUID.randomUUID(),
            "POPCAT",
            "Popcat",
            1,
            42,
            1850L,
            new BigDecimal("1182.5000"),
            new BigDecimal("18.4500"),
            2,
            List.of("BLUESKY_PUBLIC", "COINGECKO_TRENDING"),
            SNAPSHOT_AT,
            false,
            SNAPSHOT_AT
        );
        QuotePairResolution usdResolution = new QuotePairResolution(
            AssetSymbol.of("POPCAT"),
            MarketType.CRYPTO,
            CurrencyCode.USD,
            CurrencyCode.USD,
            "POPCAT/USD",
            false,
            null
        );
        List<SocialSourceStatus> statuses = sampleSourceStatuses();
        PageResult<SocialSignalWithNavigation> pageResult = new PageResult<>(
            List.of(new SocialSignalWithNavigation(popcat, usdResolution)),
            0,
            25,
            1L,
            1,
            SNAPSHOT_AT,
            false,
            DataFreshnessStatus.PARTIAL,
            CurrencyCode.USD
        );

        when(querySocialUseCase.listRanking(eq("POPCAT"), eq("engagementScore"), eq(false), eq(0), eq(25)))
            .thenReturn(new SocialRankingView(pageResult, statuses, SocialAggregationService.NON_ADVISORY_NOTICE));

        mockMvc.perform(get("/api/v1/social/ranking")
                .param("q", "POPCAT")
                .param("sort", "engagementScore,desc")
                .param("page", "0")
                .param("size", "25"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currency").value("USD"))
            .andExpect(jsonPath("$.dataStatus").value("PARTIAL"))
            .andExpect(jsonPath("$.stale").value(false))
            .andExpect(jsonPath("$.items[0].assetSymbol").value("POPCAT"))
            .andExpect(jsonPath("$.items[0].engagementScore").value("1182.5000"))
            .andExpect(jsonPath("$.items[0].activityDeltaPct").value("18.4500"))
            .andExpect(jsonPath("$.items[0].quoteNavigation.requestedCurrency").value("USD"))
            .andExpect(jsonPath("$.items[0].quoteNavigation.resolvedCurrency").value("USD"))
            .andExpect(jsonPath("$.items[0].quoteNavigation.pairLabel").value("POPCAT/USD"))
            .andExpect(jsonPath("$.items[0].quoteNavigation.targetRoute").value("/radar?symbol=POPCAT&quote=USD"))
            .andExpect(jsonPath("$.sourceStatuses[1].sourceCode").value("X_TWITTER"))
            .andExpect(jsonPath("$.sourceStatuses[1].degraded").value(true))
            .andExpect(jsonPath("$.nonAdvisoryNotice").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/v1/social/ranking rejects non-allowlisted sort and invalid query characters with RFC 9457 400")
    void shouldRejectInvalidSortAndQuery() throws Exception {
        mockMvc.perform(get("/api/v1/social/ranking")
                .param("sort", "rank; DROP TABLE pl_social_signal--"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/social/ranking")
                .param("q", "<script>alert(1)</script>"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("GET /api/v1/social/assets/{symbol} returns influencers with https:// links and 404 for unknown assets")
    void shouldReturnSocialAssetDetailAndNotFound() throws Exception {
        UUID signalId = UUID.randomUUID();
        SocialSignal doge = new SocialSignal(
            signalId,
            "DOGE",
            "Dogecoin",
            1,
            30,
            1200L,
            new BigDecimal("600.0000"),
            new BigDecimal("12.5000"),
            3,
            List.of("BLUESKY_PUBLIC"),
            SNAPSHOT_AT,
            false,
            SNAPSHOT_AT
        );
        QuotePairResolution nav = new QuotePairResolution(
            AssetSymbol.of("DOGE"),
            MarketType.CRYPTO,
            CurrencyCode.USD,
            CurrencyCode.USD,
            "DOGE/USD",
            false,
            null
        );
        SocialInfluencer influencer = new SocialInfluencer(
            UUID.randomUUID(),
            signalId,
            "DOGE",
            "BLUESKY_PUBLIC",
            "@cryptoanalyst.bsky.social",
            "Crypto Analyst",
            "https://bsky.app/profile/cryptoanalyst.bsky.social",
            15000L,
            480L,
            3,
            new BigDecimal("292.5000"),
            SNAPSHOT_AT
        );

        when(querySocialUseCase.getAssetDetail("DOGE")).thenReturn(
            new SocialAssetDetailView(
                new SocialSignalWithNavigation(doge, nav),
                List.of(influencer),
                sampleSourceStatuses(),
                SocialAggregationService.NON_ADVISORY_NOTICE
            )
        );
        when(querySocialUseCase.getAssetDetail("UNKNOWN")).thenThrow(
            new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Ativo Social Não Encontrado",
                "Nenhum sinal social encontrado para o criptoativo UNKNOWN."
            )
        );

        mockMvc.perform(get("/api/v1/social/assets/DOGE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.signal.assetSymbol").value("DOGE"))
            .andExpect(jsonPath("$.signal.quoteNavigation.targetRoute").value("/radar?symbol=DOGE&quote=USD"))
            .andExpect(jsonPath("$.influencers[0].profileHandle").value("@cryptoanalyst.bsky.social"))
            .andExpect(jsonPath("$.influencers[0].profileUrl", startsWith("https://")))
            .andExpect(jsonPath("$.influencers[0].relevanceScore").value("292.5000"))
            .andExpect(jsonPath("$.influencers[0].externalLink").value(true));

        mockMvc.perform(get("/api/v1/social/assets/UNKNOWN"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/social/sources/status exposes isolated X_TWITTER degradation")
    void shouldExposeSourcesStatus() throws Exception {
        when(querySocialUseCase.getSourcesStatus()).thenReturn(
            new SocialSourcesOverview(DataFreshnessStatus.PARTIAL, 30, sampleSourceStatuses(), SNAPSHOT_AT)
        );

        mockMvc.perform(get("/api/v1/social/sources/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.overallStatus").value("PARTIAL"))
            .andExpect(jsonPath("$.cadenceMinutes").value(30))
            .andExpect(jsonPath("$.sources[0].sourceCode").value("BLUESKY_PUBLIC"))
            .andExpect(jsonPath("$.sources[0].availabilityStatus").value("OPERATIONAL"))
            .andExpect(jsonPath("$.sources[1].sourceCode").value("X_TWITTER"))
            .andExpect(jsonPath("$.sources[1].availabilityStatus").value("UNAVAILABLE_PAID_ONLY"))
            .andExpect(jsonPath("$.sources[1].degraded").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/social/sources/refresh returns 200 and enforces Bucket4j 429 on 4th request per minute")
    void shouldRefreshSourcesAndEnforceBucket4jRateLimit() throws Exception {
        when(querySocialUseCase.refreshSources()).thenReturn(
            new SocialSourcesOverview(DataFreshnessStatus.PARTIAL, 30, sampleSourceStatuses(), SNAPSHOT_AT)
        );

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/social/sources/refresh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cadenceMinutes").value(30));
        }

        mockMvc.perform(post("/api/v1/social/sources/refresh"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
    }

    private List<SocialSourceStatus> sampleSourceStatuses() {
        return List.of(
            new SocialSourceStatus(
                "BLUESKY_PUBLIC",
                "Bluesky (Público)",
                SocialSourceTier.FREE_PUBLIC,
                SocialSourceAvailabilityStatus.OPERATIONAL,
                false,
                null,
                SNAPSHOT_AT,
                SNAPSHOT_AT,
                SNAPSHOT_AT.plusSeconds(1800),
                SNAPSHOT_AT
            ),
            new SocialSourceStatus(
                "X_TWITTER",
                "X / Twitter",
                SocialSourceTier.RESTRICTED_OR_PAID,
                SocialSourceAvailabilityStatus.UNAVAILABLE_PAID_ONLY,
                true,
                "Fonte X / Twitter indisponível por restrição regional ou API paga.",
                null,
                SNAPSHOT_AT,
                SNAPSHOT_AT.plusSeconds(1800),
                SNAPSHOT_AT
            )
        );
    }
}
