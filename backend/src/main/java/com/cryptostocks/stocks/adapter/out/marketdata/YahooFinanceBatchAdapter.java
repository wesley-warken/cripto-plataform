package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalQuoteRecord;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Yahoo Finance batch quote & 5Y chart adapter over SafeHttpClientPort.
 * - Uses query1.finance.yahoo.com (allowlisted; never fc.yahoo.com)
 * - At most 1 controlled crumb refresh on 403; never blind retry loops
 * - Trips dedicated Resilience4j CircuitBreaker cleanly on 403/429 with Retry-After support.
 */
@Component
public class YahooFinanceBatchAdapter {

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;

    private final SafeHttpClientPort httpClient;
    private final StocksProvidersProperties properties;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final CircuitBreaker circuitBreaker;
    private final AtomicReference<CachedCrumb> crumbCache = new AtomicReference<>();

    public YahooFinanceBatchAdapter(
        SafeHttpClientPort httpClient,
        StocksProvidersProperties properties,
        JsonMapper jsonMapper,
        Clock clock
    ) {
        this.httpClient = httpClient;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.circuitBreaker = CircuitBreaker.of(
            "yahooFinance",
            CircuitBreakerConfig.custom()
                .slidingWindowSize(8)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(90))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build()
        );
    }

    public CircuitBreaker.State circuitBreakerState() {
        return circuitBreaker.getState();
    }

    public List<ExternalQuoteRecord> fetchBatchQuotes(List<String> tickers) {
        if (tickers == null || tickers.isEmpty()) {
            return List.of();
        }
        return circuitBreaker.executeSupplier(() -> fetchBatchQuotesInternal(tickers));
    }

    public List<StockOhlcvBar> fetchDailyOhlcv5Y(String ticker) {
        return circuitBreaker.executeSupplier(() -> fetchDailyOhlcvInternal(ticker));
    }

    private List<ExternalQuoteRecord> fetchBatchQuotesInternal(List<String> tickers) {
        String symbolsParam = String.join(",", tickers.stream()
            .map(t -> URLEncoder.encode(t.trim().toUpperCase(Locale.ROOT), StandardCharsets.UTF_8))
            .toList());
        String crumb = getOrRefreshCrumb(false);
        URI uri = buildQuoteUri(symbolsParam, crumb);

        HttpResponsePayload response = httpClient.get("yahooFinance", uri, buildHeaders(crumb), READ_TIMEOUT, MAX_PAYLOAD_BYTES);
        if (response.statusCode() == 403) {
            // Single controlled crumb refresh before recording failure
            crumbCache.set(null);
            String refreshedCrumb = getOrRefreshCrumb(true);
            response = httpClient.get("yahooFinance", buildQuoteUri(symbolsParam, refreshedCrumb), buildHeaders(refreshedCrumb), READ_TIMEOUT, MAX_PAYLOAD_BYTES);
        }
        verifyStatus(response);

        JsonNode root = jsonMapper.readTree(response.body());
        JsonNode results = root.path("quoteResponse").path("result");
        if (!results.isArray()) {
            return List.of();
        }

        Instant now = Instant.now(clock);
        List<ExternalQuoteRecord> quotes = new ArrayList<>();
        for (JsonNode item : results) {
            String symbol = item.path("symbol").asText("").trim().toUpperCase(Locale.ROOT);
            BigDecimal price = readPositiveDecimal(item.path("regularMarketPrice"));
            if (symbol.isEmpty() || price == null) {
                continue;
            }
            BigDecimal prevClose = readPositiveDecimal(item.path("regularMarketPreviousClose"));
            if (prevClose == null) {
                prevClose = price;
            }
            BigDecimal changePct = readDecimal(item.path("regularMarketChangePercent"));
            if (changePct == null) {
                changePct = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
            }
            BigDecimal volume = readNonNegativeDecimal(item.path("regularMarketVolume"));
            BigDecimal avgVol = readNonNegativeDecimal(item.path("averageDailyVolume3Month"));
            BigDecimal marketCap = readPositiveDecimal(item.path("marketCap"));
            BigDecimal high52 = readPositiveDecimal(item.path("fiftyTwoWeekHigh"));
            BigDecimal low52 = readPositiveDecimal(item.path("fiftyTwoWeekLow"));
            BigDecimal pe = readPositiveDecimal(item.path("trailingPE"));
            BigDecimal divYield = readNonNegativeDecimal(item.path("trailingAnnualDividendYield"));
            if (divYield != null && divYield.compareTo(BigDecimal.ONE) < 0) {
                divYield = divYield.multiply(new BigDecimal("100")).setScale(4, RoundingMode.HALF_EVEN);
            }

            quotes.add(new ExternalQuoteRecord(
                symbol,
                item.path("shortName").asText(item.path("longName").asText(symbol)),
                normalizeExchange(item.path("fullExchangeName").asText(item.path("exchange").asText("NASDAQ"))),
                price.setScale(8, RoundingMode.HALF_EVEN),
                prevClose.setScale(8, RoundingMode.HALF_EVEN),
                changePct.setScale(4, RoundingMode.HALF_EVEN),
                volume != null ? volume.setScale(8, RoundingMode.HALF_EVEN) : BigDecimal.ZERO.setScale(8, RoundingMode.HALF_EVEN),
                avgVol != null ? avgVol.setScale(8, RoundingMode.HALF_EVEN) : null,
                marketCap != null ? marketCap.setScale(8, RoundingMode.HALF_EVEN) : null,
                high52 != null ? high52.setScale(8, RoundingMode.HALF_EVEN) : null,
                low52 != null ? low52.setScale(8, RoundingMode.HALF_EVEN) : null,
                pe != null ? pe.setScale(4, RoundingMode.HALF_EVEN) : null,
                divYield != null ? divYield.setScale(4, RoundingMode.HALF_EVEN) : null,
                now
            ));
        }
        return List.copyOf(quotes);
    }

    private List<StockOhlcvBar> fetchDailyOhlcvInternal(String ticker) {
        String normalized = ticker.trim().toUpperCase(Locale.ROOT);
        URI uri = URI.create(properties.yahooBaseUrl() + "/v8/finance/chart/"
            + URLEncoder.encode(normalized, StandardCharsets.UTF_8) + "?range=5y&interval=1d");
        HttpResponsePayload response = httpClient.get("yahooFinance", uri, Map.of("Accept", "application/json"), READ_TIMEOUT, MAX_PAYLOAD_BYTES);
        verifyStatus(response);

        JsonNode root = jsonMapper.readTree(response.body());
        JsonNode result = root.path("chart").path("result");
        if (!result.isArray() || result.isEmpty()) {
            return List.of();
        }
        JsonNode first = result.get(0);
        JsonNode timestamps = first.path("timestamp");
        JsonNode quoteNode = first.path("indicators").path("quote").path(0);
        JsonNode adjNode = first.path("indicators").path("adjclose").path(0).path("adjclose");
        if (!timestamps.isArray() || quoteNode.isMissingNode()) {
            return List.of();
        }

        List<StockOhlcvBar> bars = new ArrayList<>();
        for (int i = 0; i < timestamps.size(); i++) {
            long epochSec = timestamps.get(i).asLong(0L);
            if (epochSec <= 0L) {
                continue;
            }
            BigDecimal open = readPositiveDecimal(quoteNode.path("open").path(i));
            BigDecimal high = readPositiveDecimal(quoteNode.path("high").path(i));
            BigDecimal low = readPositiveDecimal(quoteNode.path("low").path(i));
            BigDecimal close = readPositiveDecimal(quoteNode.path("close").path(i));
            if (open == null || high == null || low == null || close == null) {
                continue;
            }
            // Enforce OHLC invariants matching DB CHECK constraints
            BigDecimal safeHigh = high.max(open).max(close);
            BigDecimal safeLow = low.min(open).min(close);
            if (safeLow.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal adj = readPositiveDecimal(adjNode.path(i));
            if (adj == null) {
                adj = close;
            }
            BigDecimal vol = readNonNegativeDecimal(quoteNode.path("volume").path(i));
            if (vol == null) {
                vol = BigDecimal.ZERO;
            }
            LocalDate tradeDate = Instant.ofEpochSecond(epochSec).atZone(ZoneOffset.UTC).toLocalDate();
            Instant bucketTime = tradeDate.atStartOfDay(ZoneOffset.UTC).toInstant();
            bars.add(new StockOhlcvBar(
                normalized,
                bucketTime,
                tradeDate,
                open.setScale(8, RoundingMode.HALF_EVEN),
                safeHigh.setScale(8, RoundingMode.HALF_EVEN),
                safeLow.setScale(8, RoundingMode.HALF_EVEN),
                close.setScale(8, RoundingMode.HALF_EVEN),
                adj.setScale(8, RoundingMode.HALF_EVEN),
                vol.setScale(8, RoundingMode.HALF_EVEN)
            ));
        }
        return List.copyOf(bars);
    }

    private URI buildQuoteUri(String encodedSymbols, String crumb) {
        String base = properties.yahooBaseUrl() + "/v7/finance/quote?symbols=" + encodedSymbols;
        if (crumb != null && !crumb.isBlank()) {
            base += "&crumb=" + URLEncoder.encode(crumb, StandardCharsets.UTF_8);
        }
        return URI.create(base);
    }

    private Map<String, String> buildHeaders(String crumb) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json");
        CachedCrumb cached = crumbCache.get();
        if (cached != null && cached.cookie() != null && !cached.cookie().isBlank()) {
            headers.put("Cookie", cached.cookie());
        }
        return headers;
    }

    private String getOrRefreshCrumb(boolean forceRefresh) {
        Instant now = Instant.now(clock);
        CachedCrumb existing = crumbCache.get();
        if (!forceRefresh && existing != null && existing.expiresAt().isAfter(now)) {
            return existing.crumb();
        }
        try {
            URI crumbUri = URI.create(properties.yahooBaseUrl() + "/v1/test/getcrumb");
            HttpResponsePayload resp = httpClient.get("yahooFinance", crumbUri, Map.of("Accept", "text/plain"), Duration.ofSeconds(5), 4096);
            if (resp.statusCode() == 200) {
                String crumb = new String(resp.body(), StandardCharsets.UTF_8).trim();
                String cookie = resp.responseHeaders().getOrDefault("Set-Cookie", "");
                if (!crumb.isBlank()) {
                    crumbCache.set(new CachedCrumb(crumb, cookie, now.plus(Duration.ofMinutes(30))));
                    return crumb;
                }
            }
        } catch (RuntimeException ignored) {
            // Proceed without crumb; quote endpoint will handle 403/429 cleanly
        }
        return "";
    }

    private void verifyStatus(HttpResponsePayload response) {
        int code = response.statusCode();
        if (code == 403 || code == 429) {
            long retryAfter = parseRetryAfter(response.responseHeaders());
            throw new ProviderHttpException(
                "YAHOO_BATCH",
                code,
                retryAfter,
                "Yahoo Finance returned HTTP " + code
            );
        }
        if (code < 200 || code >= 300) {
            throw new ProviderHttpException("YAHOO_BATCH", code, 0L, "Yahoo Finance HTTP error " + code);
        }
    }

    static long parseRetryAfter(Map<String, String> headers) {
        if (headers == null) {
            return 0L;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if ("Retry-After".equalsIgnoreCase(entry.getKey()) && entry.getValue() != null) {
                try {
                    return Long.parseLong(entry.getValue().trim());
                } catch (NumberFormatException ignored) {
                    return 60L;
                }
            }
        }
        return 0L;
    }

    private BigDecimal readDecimal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        String text = node.asText("").trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal readPositiveDecimal(JsonNode node) {
        BigDecimal val = readDecimal(node);
        return (val != null && val.compareTo(BigDecimal.ZERO) > 0) ? val : null;
    }

    private BigDecimal readNonNegativeDecimal(JsonNode node) {
        BigDecimal val = readDecimal(node);
        return (val != null && val.compareTo(BigDecimal.ZERO) >= 0) ? val : null;
    }

    private String normalizeExchange(String raw) {
        String upper = raw == null ? "NASDAQ" : raw.toUpperCase(Locale.ROOT);
        if (upper.contains("NYSE") || upper.contains("NYQ")) {
            return "NYSE";
        }
        if (upper.contains("AMEX") || upper.contains("ASE")) {
            return "AMEX";
        }
        return "NASDAQ";
    }

    private record CachedCrumb(String crumb, String cookie, Instant expiresAt) {
    }
}
