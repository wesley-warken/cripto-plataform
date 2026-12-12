package com.cryptostocks.platform.adapter.in.web;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.CitedAssetNavigation;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.EnrichedNewsItem;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsFeedPage;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsQuery;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsRefreshOutcome;
import com.cryptostocks.platform.domain.news.CitedAsset;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.domain.QuotePairResolution;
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

/**
 * Web contract tests for /api/v1/news/** (T050) validating OpenAPI 3.1 payloads,
 * PT-BR accented filters, USD quoteNavigation preservation (0% BRL redirect),
 * stale-while-revalidate metadata, RFC 9457 validation/404 errors, and Bucket4j 429 protection.
 */
@WebMvcTest(controllers = NewsController.class)
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class
})
@TestPropertySource(properties = {
    "app.security.cors.allowed-origins=http://localhost:5173",
    "app.security.rate-limit.enabled=true",
    "app.security.rate-limit.ai-per-minute=3",
    "app.security.rate-limit.ai-per-hour=15"
})
class NewsControllerContractTest {

    private static final Instant AS_OF = Instant.parse("2026-12-01T15:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @MockitoBean
    private QueryNewsUseCase queryNewsUseCase;

    @BeforeEach
    void resetRateLimiters() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("GET /api/v1/news supports PT-BR accented q, symbol, category filters and preserves USD quoteNavigation")
    void shouldListNewsWithCombinedPtBrFiltersAndPreserveUsdQuoteNavigation() throws Exception {
        UUID newsId = UUID.fromString("11111111-2222-3333-4444-555555555555");
        CitedAsset popcat = CitedAsset.of(AssetSymbol.of("POPCAT"), MarketType.CRYPTO, "Popcat");
        MarketNewsItem item = new MarketNewsItem(
            newsId,
            "https://www.coindesk.com/markets/popcat-inflacao-global",
            MarketNewsItem.computeUrlHash("https://www.coindesk.com/markets/popcat-inflacao-global"),
            "Inflação global e liquidez impulsionam volume em Popcat",
            "Resumo informativo sobre o impacto macroeconômico em criptoativos.",
            "CoinDesk",
            "www.coindesk.com",
            List.of(NewsCategory.CRYPTO, NewsCategory.MACRO),
            "pt-BR",
            AS_OF.minusSeconds(300),
            AS_OF,
            List.of(popcat)
        );
        EnrichedNewsItem enriched = new EnrichedNewsItem(
            item,
            List.of(new CitedAssetNavigation(
                popcat,
                new QuotePairResolution(
                    AssetSymbol.of("POPCAT"),
                    MarketType.CRYPTO,
                    CurrencyCode.USD,
                    CurrencyCode.USD,
                    "POPCAT/USD",
                    false,
                    null
                )
            ))
        );

        NewsFeedPage feedPage = new NewsFeedPage(
            new PageResult<>(List.of(enriched), 0, 10, 1, 1, AS_OF, false, DataFreshnessStatus.FRESH, CurrencyCode.USD),
            null,
            MarketNewsItem.NON_ADVISORY_NOTICE
        );
        when(queryNewsUseCase.listNews(any(NewsQuery.class))).thenReturn(feedPage);

        mockMvc.perform(get("/api/v1/news")
                .param("q", "Inflação")
                .param("symbol", "POPCAT")
                .param("category", "CRYPTO")
                .param("page", "0")
                .param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value(newsId.toString()))
            .andExpect(jsonPath("$.items[0].externalSource").value(true))
            .andExpect(jsonPath("$.items[0].sourceHost").value("www.coindesk.com"))
            .andExpect(jsonPath("$.items[0].canonicalUrl").value("https://www.coindesk.com/markets/popcat-inflacao-global"))
            .andExpect(jsonPath("$.items[0].categories[0]").value("CRYPTO"))
            .andExpect(jsonPath("$.items[0].citedAssets[0].displayLabel").value("POPCAT"))
            .andExpect(jsonPath("$.items[0].citedAssets[0].quoteNavigation.resolvedCurrency").value("USD"))
            .andExpect(jsonPath("$.items[0].citedAssets[0].quoteNavigation.pairLabel").value("POPCAT/USD"))
            .andExpect(jsonPath("$.items[0].citedAssets[0].quoteNavigation.fallbackToUsdApplied").value(false))
            .andExpect(jsonPath("$.items[0].citedAssets[0].quoteNavigation.targetRoute").value("/radar?symbol=POPCAT&quote=USD"))
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(10))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.totalPages").value(1))
            .andExpect(jsonPath("$.asOf").value(AS_OF.toString()))
            .andExpect(jsonPath("$.stale").value(false))
            .andExpect(jsonPath("$.dataStatus").value("FRESH"))
            .andExpect(jsonPath("$.currency").value("USD"))
            .andExpect(jsonPath("$.nonAdvisoryNotice").isNotEmpty());

        verify(queryNewsUseCase).listNews(new NewsQuery("Inflação", "POPCAT", NewsCategory.CRYPTO, 0, 10));
    }

    @Test
    @DisplayName("GET /api/v1/news returns 200 on empty filter match and exposes stale=true + asOf when degraded")
    void shouldReturnEmptyState200AndStaleMetadata() throws Exception {
        NewsFeedPage emptyStalePage = new NewsFeedPage(
            new PageResult<>(List.of(), 0, 25, 0, 0, AS_OF, true, DataFreshnessStatus.STALE, CurrencyCode.USD),
            "Provedores de notícias temporariamente indisponíveis; exibindo as últimas publicações carregadas.",
            MarketNewsItem.NON_ADVISORY_NOTICE
        );
        when(queryNewsUseCase.listNews(any(NewsQuery.class))).thenReturn(emptyStalePage);

        mockMvc.perform(get("/api/v1/news").param("q", "SemResultado"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(0)))
            .andExpect(jsonPath("$.stale").value(true))
            .andExpect(jsonPath("$.dataStatus").value("STALE"))
            .andExpect(jsonPath("$.asOf").value(AS_OF.toString()))
            .andExpect(jsonPath("$.staleNoticePtBr").isNotEmpty())
            .andExpect(jsonPath("$.nonAdvisoryNotice").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/v1/news rejects unsafe q or invalid symbol with RFC 9457 400 VALIDATION_ERROR")
    void shouldRejectInvalidQueryParamsWithRfc9457() throws Exception {
        mockMvc.perform(get("/api/v1/news").param("q", "<script>alert(1)</script>"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.violations[0].field").value("q"));

        mockMvc.perform(get("/api/v1/news").param("symbol", "BAD$TICKER!"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.violations[0].field").value("symbol"));
    }

    @Test
    @DisplayName("GET /api/v1/news/{id} returns 200 for existing article and 404 RFC 9457 when missing")
    void shouldGetNewsDetail200AndNotFound404() throws Exception {
        UUID existingId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        UUID missingId = UUID.fromString("99999999-9999-9999-9999-999999999999");

        CitedAsset nvda = CitedAsset.of(AssetSymbol.of("NVDA"), MarketType.US_STOCK, "NVIDIA Corp.");
        MarketNewsItem item = new MarketNewsItem(
            existingId,
            "https://search.cnbc.com/articles/nvda-chips",
            MarketNewsItem.computeUrlHash("https://search.cnbc.com/articles/nvda-chips"),
            "Nvidia amplia capacidade de data centers",
            "Resumo objetivo da demanda global por GPUs.",
            "CNBC",
            "search.cnbc.com",
            List.of(NewsCategory.STOCKS, NewsCategory.MACRO),
            "en",
            AS_OF.minusSeconds(120),
            AS_OF,
            List.of(nvda)
        );
        EnrichedNewsItem enriched = new EnrichedNewsItem(
            item,
            List.of(new CitedAssetNavigation(
                nvda,
                new QuotePairResolution(
                    AssetSymbol.of("NVDA"),
                    MarketType.US_STOCK,
                    CurrencyCode.USD,
                    CurrencyCode.USD,
                    "NVDA/USD",
                    false,
                    null
                )
            ))
        );
        when(queryNewsUseCase.getNewsById(existingId)).thenReturn(enriched);
        when(queryNewsUseCase.getNewsById(missingId)).thenThrow(new PlatformException(
            ErrorCode.RESOURCE_NOT_FOUND,
            404,
            "Notícia Não Encontrada",
            "A notícia solicitada não foi encontrada no catálogo atual."
        ));

        mockMvc.perform(get("/api/v1/news/{id}", existingId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(existingId.toString()))
            .andExpect(jsonPath("$.externalSource").value(true))
            .andExpect(jsonPath("$.citedAssets[0].quoteNavigation.targetRoute").value("/stocks/ticker/NVDA?quote=USD"));

        mockMvc.perform(get("/api/v1/news/{id}", missingId))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
            .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("POST /api/v1/news/refresh returns 200 and enforces Bucket4j 429 with Retry-After after 3 req/min")
    void shouldRefreshNews200AndEnforceBucket4jRateLimit429() throws Exception {
        when(queryNewsUseCase.refreshNews()).thenReturn(new NewsRefreshOutcome(
            true,
            5,
            AS_OF,
            false,
            "Feed de notícias atualizado com 5 nova(s) publicação(ões)."
        ));

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/news/refresh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshed").value(true))
                .andExpect(jsonPath("$.newlyIngestedCount").value(5))
                .andExpect(jsonPath("$.asOf").value(AS_OF.toString()))
                .andExpect(jsonPath("$.stale").value(false))
                .andExpect(jsonPath("$.messagePtBr").isNotEmpty());
        }

        mockMvc.perform(post("/api/v1/news/refresh"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
    }
}
