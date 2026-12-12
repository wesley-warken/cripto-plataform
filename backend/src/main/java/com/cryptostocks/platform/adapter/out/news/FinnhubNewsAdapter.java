package com.cryptostocks.platform.adapter.out.news;

import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finnhub Free market news collector strictly scoped to the unified macro & crypto feed
 * (/api/v1/news?category=general and /api/v1/news?category=crypto).
 * NEVER invokes /company-news (exclusively owned by 004 stocks st_stock_news).
 */
@Component
public class FinnhubNewsAdapter implements NewsFeedProviderPort {

    private static final Logger log = LoggerFactory.getLogger(FinnhubNewsAdapter.class);

    public static final String PROVIDER_KEY = "FINNHUB_FREE";
    static final URI GENERAL_NEWS_URI = URI.create("https://finnhub.io/api/v1/news?category=general");
    static final URI CRYPTO_NEWS_URI = URI.create("https://finnhub.io/api/v1/news?category=crypto");

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 1_500_000;
    private static final int MAX_ARTICLES_PER_CATEGORY = 40;

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String apiKey;

    public FinnhubNewsAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        @Value("${app.external.finnhub-api-key:}") String apiKey
    ) {
        this.safeHttpClient = Objects.requireNonNull(safeHttpClient, "safeHttpClient must not be null");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    @Override
    public String providerKey() {
        return PROVIDER_KEY;
    }

    @Override
    public ProviderFetchResult fetchLatestArticles() {
        if (apiKey.isBlank()) {
            return ProviderFetchResult.unavailable(
                PROVIDER_KEY,
                "Chave FINNHUB_API_KEY não configurada; mantendo demais fontes gratuitas ativas."
            );
        }

        List<RawNewsArticle> collected = new ArrayList<>();
        int successfulCategories = 0;
        String lastFailure = null;

        CategoryFetch generalResult = fetchCategory(GENERAL_NEWS_URI, List.of(NewsCategory.MACRO));
        if (generalResult.succeeded()) {
            successfulCategories++;
            collected.addAll(generalResult.articles());
        } else {
            lastFailure = generalResult.failureReason();
        }

        CategoryFetch cryptoResult = fetchCategory(CRYPTO_NEWS_URI, List.of(NewsCategory.CRYPTO));
        if (cryptoResult.succeeded()) {
            successfulCategories++;
            collected.addAll(cryptoResult.articles());
        } else {
            lastFailure = cryptoResult.failureReason();
        }

        if (successfulCategories == 0) {
            return ProviderFetchResult.unavailable(
                PROVIDER_KEY,
                lastFailure != null ? lastFailure : "Finnhub News temporariamente indisponível."
            );
        }
        return ProviderFetchResult.success(PROVIDER_KEY, collected);
    }

    private CategoryFetch fetchCategory(URI targetUri, List<NewsCategory> hintCategories) {
        try {
            SafeHttpClientPort.HttpResponsePayload payload = safeHttpClient.get(
                PROVIDER_KEY,
                targetUri,
                Map.of(
                    "Accept", "application/json",
                    "X-Finnhub-Token", apiKey
                ),
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );

            if (payload.statusCode() == 429) {
                log.warn("Finnhub news rate limit hit on {}", targetUri.getQuery());
                return new CategoryFetch(false, List.of(), "Limite temporário de requisições da Finnhub atingido.");
            }
            if (payload.statusCode() != 200) {
                log.warn("Finnhub news returned HTTP {} for {}", payload.statusCode(), targetUri.getQuery());
                return new CategoryFetch(false, List.of(), "Finnhub retornou status HTTP " + payload.statusCode() + ".");
            }

            List<RawNewsArticle> parsed = parseFinnhubArray(payload.body(), hintCategories);
            return new CategoryFetch(true, parsed, null);
        } catch (RuntimeException ex) {
            log.warn("Finnhub news fetch failed ({}): {}", targetUri.getQuery(), textSanitizer.sanitizeForLog(ex.getMessage()));
            return new CategoryFetch(false, List.of(), "Falha temporária ao consultar Finnhub News.");
        }
    }

    List<RawNewsArticle> parseFinnhubArray(byte[] body, List<NewsCategory> defaultCategories) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        if (root == null || !root.isArray()) {
            return List.of();
        }

        List<RawNewsArticle> result = new ArrayList<>();
        int count = 0;
        for (JsonNode item : root) {
            if (count >= MAX_ARTICLES_PER_CATEGORY) {
                break;
            }
            String url = readText(item, "url");
            String headline = readText(item, "headline");
            if (url.isBlank() || headline.isBlank()) {
                continue;
            }
            String summary = readText(item, "summary");
            String source = readText(item, "source");
            if (source.isBlank()) {
                source = "Finnhub";
            }
            long epochSeconds = readEpochSeconds(item.get("datetime"));
            Instant publishedAt = epochSeconds > 0 ? Instant.ofEpochSecond(epochSeconds) : Instant.now(clock);

            List<NewsCategory> categories = new ArrayList<>(defaultCategories);
            String rawCategory = readText(item, "category").toLowerCase(Locale.ROOT);
            if ("crypto".equals(rawCategory) && !categories.contains(NewsCategory.CRYPTO)) {
                categories.add(NewsCategory.CRYPTO);
            } else if ("general".equals(rawCategory) && !categories.contains(NewsCategory.MACRO)) {
                categories.add(NewsCategory.MACRO);
            }

            List<String> relatedSymbols = parseRelatedSymbols(readText(item, "related"));
            result.add(new RawNewsArticle(
                url,
                headline,
                summary,
                source,
                "en",
                publishedAt,
                categories,
                relatedSymbols
            ));
            count++;
        }
        return result;
    }

    private String readText(JsonNode node, String fieldName) {
        if (node == null) {
            return "";
        }
        JsonNode child = node.get(fieldName);
        if (child == null || child.isNull()) {
            return "";
        }
        return child.isString() ? child.asString("") : child.asString("");
    }

    private long readEpochSeconds(JsonNode node) {
        if (node == null || node.isNull()) {
            return 0L;
        }
        if (node.isNumber()) {
            return node.longValue(0L);
        }
        try {
            return Long.parseLong(node.asString("0").trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private List<String> parseRelatedSymbols(String related) {
        if (related == null || related.isBlank()) {
            return List.of();
        }
        return Arrays.stream(related.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty() && s.length() <= 24)
            .toList();
    }

    private record CategoryFetch(boolean succeeded, List<RawNewsArticle> articles, String failureReason) {}
}
