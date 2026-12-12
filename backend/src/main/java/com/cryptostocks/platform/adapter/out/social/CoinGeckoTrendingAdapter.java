package com.cryptostocks.platform.adapter.out.social;

import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * CoinGecko Demo API /api/v3/search/trending adapter.
 * Reconciled platform budget: 60-minute cache TTL (720 req/month = 7.2% of 10k Demo quota),
 * Resilience4j retry cap max 1 on transient errors (NEVER retries HTTP 429), and adaptive backoff
 * extending cache/retry window 60m -> 120m on HTTP 429.
 */
@Component
public class CoinGeckoTrendingAdapter implements SocialFeedProviderPort {

    public static final String SOURCE_CODE = "COINGECKO_TRENDING";
    public static final String CACHE_NAME = "platform:coingecko-trending";
    public static final Duration NORMAL_CACHE_TTL = Duration.ofMinutes(60);
    public static final Duration RATE_LIMITED_BACKOFF_TTL = Duration.ofMinutes(120);

    private static final String DISPLAY_NAME = "CoinGecko Trending";
    private static final String CACHE_KEY = "trending-snapshot";
    private static final URI TRENDING_URI = URI.create("https://api.coingecko.com/api/v3/search/trending");
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_PAYLOAD_BYTES = 512 * 1024;
    private static final Duration DEGRADED_RETRY_INTERVAL = Duration.ofMinutes(30);

    private static final Logger log = LoggerFactory.getLogger(CoinGeckoTrendingAdapter.class);

    private final SafeHttpClientPort safeHttpClient;
    private final CacheManager cacheManager;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final String demoApiKey;
    private final Retry transientRetry;

    private final AtomicReference<CachedTrendingPayload> lastKnownGood = new AtomicReference<>();
    private final AtomicReference<Instant> adaptiveBackoffUntil = new AtomicReference<>();
    private final AtomicReference<Duration> activeTtl = new AtomicReference<>(NORMAL_CACHE_TTL);

    public CoinGeckoTrendingAdapter(
        SafeHttpClientPort safeHttpClient,
        CacheManager cacheManager,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        @Value("${app.external.coingecko-demo-api-key:}") String demoApiKey
    ) {
        this.safeHttpClient = Objects.requireNonNull(safeHttpClient, "safeHttpClient must not be null");
        this.cacheManager = cacheManager;
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
        this.demoApiKey = demoApiKey == null ? "" : demoApiKey.trim();

        RetryConfig retryConfig = RetryConfig.custom()
            .maxAttempts(2) // 1 initial attempt + at most 1 retry on transient transport/5xx (NEVER 429)
            .waitDuration(Duration.ofMillis(250))
            .retryOnException(ex -> ex instanceof TransientCoinGeckoException)
            .build();
        this.transientRetry = Retry.of("coingecko-trending", retryConfig);
    }

    @Override
    public String sourceCode() {
        return SOURCE_CODE;
    }

    @Override
    public String displayName() {
        return DISPLAY_NAME;
    }

    @Override
    public SocialSourceTier sourceTier() {
        return SocialSourceTier.FREE_PUBLIC;
    }

    public Duration currentEffectiveTtl() {
        return activeTtl.get();
    }

    public Instant currentBackoffUntil() {
        return adaptiveBackoffUntil.get();
    }

    public void resetStateForTests() {
        lastKnownGood.set(null);
        adaptiveBackoffUntil.set(null);
        activeTtl.set(NORMAL_CACHE_TTL);
        Cache cache = resolveCache();
        if (cache != null) {
            cache.clear();
        }
    }

    @Override
    public SocialFeedFetchResult fetchSnapshot(Instant now) {
        Objects.requireNonNull(now, "now must not be null");

        Instant backoffUntil = adaptiveBackoffUntil.get();
        if (backoffUntil != null && now.isBefore(backoffUntil)) {
            CachedTrendingPayload fallback = lastKnownGood.get();
            SocialSourceStatus rateLimitedStatus = new SocialSourceStatus(
                SOURCE_CODE,
                DISPLAY_NAME,
                SocialSourceTier.FREE_PUBLIC,
                SocialSourceAvailabilityStatus.RATE_LIMITED,
                true,
                "CoinGecko Trending em backoff adaptativo de 120 minutos após HTTP 429. "
                    + "Exibindo a última leitura válida em cache.",
                fallback != null ? fallback.fetchedAt() : null,
                now,
                backoffUntil,
                now
            );
            return new SocialFeedFetchResult(
                rateLimitedStatus,
                fallback != null ? fallback.metrics() : List.of()
            );
        }

        CachedTrendingPayload cached = getValidCachedPayload(now);
        if (cached != null) {
            SocialSourceStatus cachedStatus = new SocialSourceStatus(
                SOURCE_CODE,
                DISPLAY_NAME,
                SocialSourceTier.FREE_PUBLIC,
                SocialSourceAvailabilityStatus.OPERATIONAL,
                false,
                null,
                cached.fetchedAt(),
                cached.fetchedAt(),
                cached.expiresAt(),
                now
            );
            return new SocialFeedFetchResult(cachedStatus, cached.metrics());
        }

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json");
        if (!demoApiKey.isBlank()) {
            headers.put("x-cg-demo-api-key", demoApiKey);
        }

        try {
            SafeHttpClientPort.HttpResponsePayload response = Retry.decorateSupplier(
                transientRetry,
                () -> executeOnce(headers)
            ).get();

            int status = response.statusCode();
            if (status == 429) {
                Duration backoff = resolveRateLimitBackoff(response.responseHeaders());
                Instant nextRetry = now.plus(backoff);
                adaptiveBackoffUntil.set(nextRetry);
                activeTtl.set(backoff);
                CachedTrendingPayload fallback = lastKnownGood.get();
                SocialSourceStatus rateLimitedStatus = new SocialSourceStatus(
                    SOURCE_CODE,
                    DISPLAY_NAME,
                    SocialSourceTier.FREE_PUBLIC,
                    SocialSourceAvailabilityStatus.RATE_LIMITED,
                    true,
                    "Limite temporário da API CoinGecko Demo (HTTP 429) atingido; intervalo ampliado de 60 para 120 minutos.",
                    fallback != null ? fallback.fetchedAt() : null,
                    now,
                    nextRetry,
                    now
                );
                return new SocialFeedFetchResult(
                    rateLimitedStatus,
                    fallback != null ? fallback.metrics() : List.of()
                );
            }

            if (status == 403 || status == 451) {
                CachedTrendingPayload fallback = lastKnownGood.get();
                SocialSourceStatus restrictedStatus = new SocialSourceStatus(
                    SOURCE_CODE,
                    DISPLAY_NAME,
                    SocialSourceTier.FREE_PUBLIC,
                    SocialSourceAvailabilityStatus.UNAVAILABLE_REGIONAL,
                    true,
                    "CoinGecko Trending retornou acesso restrito (HTTP " + status + ").",
                    fallback != null ? fallback.fetchedAt() : null,
                    now,
                    now.plus(DEGRADED_RETRY_INTERVAL),
                    now
                );
                return new SocialFeedFetchResult(
                    restrictedStatus,
                    fallback != null ? fallback.metrics() : List.of()
                );
            }

            if (status != 200) {
                return buildDegradedResult(now, "CoinGecko Trending retornou HTTP " + status + ".");
            }

            List<RawAssetSocialMetrics> parsed = parseTrendingPayload(response.body());
            Instant expiresAt = now.plus(NORMAL_CACHE_TTL);
            CachedTrendingPayload fresh = new CachedTrendingPayload(parsed, now, expiresAt);
            storeInCache(fresh);
            lastKnownGood.set(fresh);
            adaptiveBackoffUntil.set(null);
            activeTtl.set(NORMAL_CACHE_TTL);

            SocialSourceStatus okStatus = new SocialSourceStatus(
                SOURCE_CODE,
                DISPLAY_NAME,
                SocialSourceTier.FREE_PUBLIC,
                SocialSourceAvailabilityStatus.OPERATIONAL,
                false,
                null,
                now,
                now,
                expiresAt,
                now
            );
            return new SocialFeedFetchResult(okStatus, parsed);
        } catch (RuntimeException ex) {
            log.warn("CoinGecko Trending fetch failed after capped retry: {}",
                textSanitizer.sanitizeForLog(ex.getMessage()));
            return buildDegradedResult(
                now,
                "CoinGecko Trending temporariamente indisponível. Última leitura válida preservada."
            );
        }
    }

    private SafeHttpClientPort.HttpResponsePayload executeOnce(Map<String, String> headers) {
        try {
            SafeHttpClientPort.HttpResponsePayload response = safeHttpClient.get(
                SOURCE_CODE,
                TRENDING_URI,
                headers,
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );
            if (response.statusCode() >= 500) {
                throw new TransientCoinGeckoException("CoinGecko HTTP " + response.statusCode());
            }
            return response;
        } catch (TransientCoinGeckoException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new TransientCoinGeckoException("CoinGecko transport failure: " + ex.getMessage(), ex);
        }
    }

    private SocialFeedFetchResult buildDegradedResult(Instant now, String notice) {
        CachedTrendingPayload fallback = lastKnownGood.get();
        SocialSourceStatus degraded = new SocialSourceStatus(
            SOURCE_CODE,
            DISPLAY_NAME,
            SocialSourceTier.FREE_PUBLIC,
            SocialSourceAvailabilityStatus.DEGRADED,
            true,
            notice,
            fallback != null ? fallback.fetchedAt() : null,
            now,
            now.plus(DEGRADED_RETRY_INTERVAL),
            now
        );
        return new SocialFeedFetchResult(
            degraded,
            fallback != null ? fallback.metrics() : List.of()
        );
    }

    private List<RawAssetSocialMetrics> parseTrendingPayload(byte[] body) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode coins = root.get("coins");
        if (coins == null || !coins.isArray()) {
            return List.of();
        }

        List<RawAssetSocialMetrics> results = new ArrayList<>();
        int index = 0;
        for (JsonNode wrapper : coins) {
            index++;
            JsonNode item = wrapper.has("item") ? wrapper.get("item") : wrapper;
            if (item == null || item.isNull()) {
                continue;
            }
            String rawSymbol = readText(item, "symbol");
            if (rawSymbol == null) {
                continue;
            }
            String cleanSymbol = textSanitizer.toStrictPlainText(rawSymbol, 24).toUpperCase(Locale.ROOT);
            if (cleanSymbol.isBlank()) {
                continue;
            }
            try {
                AssetSymbol.of(cleanSymbol);
            } catch (IllegalArgumentException ex) {
                continue;
            }

            String rawName = readText(item, "name");
            String cleanName = rawName != null
                ? textSanitizer.toStrictPlainText(rawName, 120)
                : cleanSymbol;
            if (cleanName.isBlank()) {
                cleanName = cleanSymbol;
            }

            Integer trendingRank = resolveTrendingRank(item, index);
            results.add(new RawAssetSocialMetrics(
                cleanSymbol,
                cleanName,
                0,
                0L,
                trendingRank,
                List.of()
            ));
        }
        return List.copyOf(results);
    }

    private Integer resolveTrendingRank(JsonNode item, int fallbackIndex) {
        if (item.has("score")) {
            JsonNode scoreNode = item.get("score");
            if (scoreNode != null && !scoreNode.isNull() && scoreNode.isValueNode()) {
                try {
                    int score = scoreNode.asInt(-1);
                    if (score >= 0) {
                        return score + 1;
                    }
                } catch (RuntimeException ignored) {
                    // fall back to sequential index
                }
            }
        }
        return fallbackIndex;
    }

    private Duration resolveRateLimitBackoff(Map<String, String> responseHeaders) {
        Duration backoff = RATE_LIMITED_BACKOFF_TTL;
        if (responseHeaders == null || responseHeaders.isEmpty()) {
            return backoff;
        }
        for (Map.Entry<String, String> entry : responseHeaders.entrySet()) {
            if ("retry-after".equalsIgnoreCase(entry.getKey()) && entry.getValue() != null) {
                try {
                    long headerSeconds = Long.parseLong(entry.getValue().trim());
                    if (headerSeconds > backoff.toSeconds()) {
                        backoff = Duration.ofSeconds(Math.min(headerSeconds, Duration.ofHours(6).toSeconds()));
                    }
                } catch (NumberFormatException ignored) {
                    // keep adaptive 120-minute window
                }
            }
        }
        return backoff;
    }

    private CachedTrendingPayload getValidCachedPayload(Instant now) {
        Cache cache = resolveCache();
        if (cache != null) {
            CachedTrendingPayload fromCache = cache.get(CACHE_KEY, CachedTrendingPayload.class);
            if (fromCache != null && now.isBefore(fromCache.expiresAt())) {
                return fromCache;
            }
        }
        CachedTrendingPayload fallback = lastKnownGood.get();
        if (fallback != null && now.isBefore(fallback.expiresAt())) {
            return fallback;
        }
        return null;
    }

    private void storeInCache(CachedTrendingPayload payload) {
        Cache cache = resolveCache();
        if (cache != null) {
            cache.put(CACHE_KEY, payload);
        }
    }

    private Cache resolveCache() {
        return cacheManager != null ? cacheManager.getCache(CACHE_NAME) : null;
    }

    private static String readText(JsonNode parent, String field) {
        if (parent == null || !parent.has(field)) {
            return null;
        }
        JsonNode node = parent.get(field);
        if (node == null || node.isNull() || !node.isValueNode()) {
            return null;
        }
        String text = node.asString();
        return text == null || text.isBlank() ? null : text;
    }

    public record CachedTrendingPayload(
        List<RawAssetSocialMetrics> metrics,
        Instant fetchedAt,
        Instant expiresAt
    ) {
        public CachedTrendingPayload {
            metrics = metrics == null ? List.of() : List.copyOf(metrics);
        }
    }

    private static final class TransientCoinGeckoException extends RuntimeException {
        TransientCoinGeckoException(String message) {
            super(message);
        }

        TransientCoinGeckoException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
