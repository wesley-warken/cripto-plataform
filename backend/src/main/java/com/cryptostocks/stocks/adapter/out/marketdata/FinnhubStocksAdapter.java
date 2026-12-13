package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalCorporateNewsRecord;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalQuoteRecord;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finnhub Free Tier adapter (<= 60 req/min) for US equities failover quotes (/quote),
 * metrics (/stock/metric), earnings (/calendar/earnings), IPOs (/calendar/ipo),
 * and STRICTLY corporate per-ticker news (/company-news — NEVER /news?category=general,crypto!).
 */
@Component
public class FinnhubStocksAdapter {

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_PAYLOAD_BYTES = 2 * 1024 * 1024;

    private final SafeHttpClientPort httpClient;
    private final StocksProvidersProperties properties;
    private final TextSanitizerPort textSanitizer;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final RateLimiter rateLimiter;

    public FinnhubStocksAdapter(
        SafeHttpClientPort httpClient,
        StocksProvidersProperties properties,
        TextSanitizerPort textSanitizer,
        JsonMapper jsonMapper,
        Clock clock
    ) {
        this.httpClient = httpClient;
        this.properties = properties;
        this.textSanitizer = textSanitizer;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.rateLimiter = RateLimiter.of(
            "finnhubStocks",
            RateLimiterConfig.custom()
                .limitForPeriod(55)
                .limitRefreshPeriod(Duration.ofMinutes(1))
                .timeoutDuration(Duration.ofMillis(250))
                .build()
        );
    }

    public boolean isConfigured() {
        return properties.finnhubApiKey() != null && !properties.finnhubApiKey().isBlank();
    }

    public Optional<ExternalQuoteRecord> fetchQuote(String ticker) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        URI uri = URI.create(properties.finnhubBaseUrl() + "/quote?symbol="
            + URLEncoder.encode(normalized, StandardCharsets.UTF_8));
        HttpResponsePayload resp = RateLimiter.decorateSupplier(
            rateLimiter,
            () -> httpClient.get("finnhubStocks", uri, authHeaders(), READ_TIMEOUT, MAX_PAYLOAD_BYTES)
        ).get();
        verifyStatus(resp);

        JsonNode root = jsonMapper.readTree(resp.body());
        BigDecimal current = readPositiveDecimal(root.path("c"));
        if (current == null) {
            return Optional.empty();
        }
        BigDecimal prevClose = readPositiveDecimal(root.path("pc"));
        if (prevClose == null) {
            prevClose = current;
        }
        BigDecimal changePct = readDecimal(root.path("dp"));
        if (changePct == null) {
            changePct = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
        }
        return Optional.of(new ExternalQuoteRecord(
            normalized,
            normalized,
            "NASDAQ",
            current.setScale(8, RoundingMode.HALF_EVEN),
            prevClose.setScale(8, RoundingMode.HALF_EVEN),
            changePct.setScale(4, RoundingMode.HALF_EVEN),
            BigDecimal.ZERO.setScale(8, RoundingMode.HALF_EVEN),
            null,
            null,
            null,
            null,
            null,
            null,
            Instant.now(clock)
        ));
    }

    /**
     * Fetches corporate news strictly via Finnhub /company-news?symbol=...&from=...&to=...
     * NEVER calls /news?category=general or /news?category=crypto (owned exclusively by 007 platform).
     */
    public List<ExternalCorporateNewsRecord> fetchCompanyNews(String ticker, LocalDate fromDate, LocalDate toDate) {
        if (!isConfigured()) {
            return List.of();
        }
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        URI uri = URI.create(properties.finnhubBaseUrl() + "/company-news?symbol="
            + URLEncoder.encode(normalized, StandardCharsets.UTF_8)
            + "&from=" + fromDate + "&to=" + toDate);

        HttpResponsePayload resp = RateLimiter.decorateSupplier(
            rateLimiter,
            () -> httpClient.get("finnhubStocks", uri, authHeaders(), READ_TIMEOUT, MAX_PAYLOAD_BYTES)
        ).get();
        verifyStatus(resp);

        JsonNode arr = jsonMapper.readTree(resp.body());
        if (!arr.isArray()) {
            return List.of();
        }

        List<ExternalCorporateNewsRecord> results = new ArrayList<>();
        for (JsonNode item : arr) {
            String rawUrl = item.path("url").asText("");
            String rawHeadline = item.path("headline").asText("");
            if (rawUrl.isBlank() || rawHeadline.isBlank()) {
                continue;
            }
            try {
                String safeUrl = textSanitizer.sanitizeExternalHttpsUrl(rawUrl);
                String safeTitle = textSanitizer.toStrictPlainText(rawHeadline, 320);
                String safeSummary = textSanitizer.toStrictPlainText(item.path("summary").asText(""), 1200);
                String source = textSanitizer.toStrictPlainText(item.path("source").asText("FINNHUB_COMPANY_NEWS"), 80);
                long epochSec = item.path("datetime").asLong(0L);
                Instant publishedAt = epochSec > 0 ? Instant.ofEpochSecond(epochSec) : Instant.now(clock);
                if (!safeTitle.isBlank()) {
                    results.add(new ExternalCorporateNewsRecord(
                        safeTitle,
                        safeSummary.isBlank() ? null : safeSummary,
                        source.isBlank() ? "FINNHUB_COMPANY_NEWS" : source,
                        safeUrl,
                        publishedAt,
                        List.of(normalized)
                    ));
                }
            } catch (RuntimeException ignored) {
                // Skip invalid or unsafe external URLs cleanly
            }
        }
        return List.copyOf(results);
    }

    private Map<String, String> authHeaders() {
        return Map.of(
            "X-Finnhub-Token", properties.finnhubApiKey(),
            "Accept", "application/json"
        );
    }

    private void verifyStatus(HttpResponsePayload response) {
        int code = response.statusCode();
        if (code == 403 || code == 429) {
            throw new ProviderHttpException(
                "FINNHUB_FALLBACK",
                code,
                YahooFinanceBatchAdapter.parseRetryAfter(response.responseHeaders()),
                "Finnhub returned HTTP " + code
            );
        }
        if (code < 200 || code >= 300) {
            throw new ProviderHttpException("FINNHUB_FALLBACK", code, 0L, "Finnhub HTTP error " + code);
        }
    }

    private BigDecimal readDecimal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        try {
            return new BigDecimal(node.asText("").trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal readPositiveDecimal(JsonNode node) {
        BigDecimal v = readDecimal(node);
        return (v != null && v.compareTo(BigDecimal.ZERO) > 0) ? v : null;
    }
}
