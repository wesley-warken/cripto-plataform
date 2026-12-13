package com.cryptostocks.radar.adapter.out.marketdata;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Binance Public Data adapter (100% free, zero API key):
 * - Enforces internal 4500 wt/min ceiling via X-MBX-USED-WEIGHT-1M tracking
 * - Respects HTTP 429 + Retry-After cooldown without retry storms
 * - Routes all calls strictly through SafeHttpClientPort (SSRF-hardened).
 */
@Component
public class BinancePublicAdapter implements BinanceMarketPort {

    private static final Logger log = LoggerFactory.getLogger(BinancePublicAdapter.class);
    private static final String SOURCE_KEY = "binance";
    private static final String DEFAULT_BASE_URL = "https://api.binance.com/api/v3";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_TICKER_PAYLOAD_BYTES = 8 * 1024 * 1024;
    private static final int MAX_KLINE_PAYLOAD_BYTES = 1_500_000;

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String baseUrl;
    private final int weightBudgetPerMin;

    private final AtomicInteger lastUsedWeight1m = new AtomicInteger(0);
    private final AtomicReference<Instant> cooldownUntil = new AtomicReference<>(Instant.EPOCH);

    @Autowired
    public BinancePublicAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        @Value("${app.radar.binance-weight-budget-per-min:4500}") int weightBudgetPerMin
    ) {
        this(safeHttpClient, jsonMapper, textSanitizer, clock, DEFAULT_BASE_URL, weightBudgetPerMin);
    }

    public BinancePublicAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        String baseUrl,
        int weightBudgetPerMin
    ) {
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
        this.baseUrl = baseUrl;
        this.weightBudgetPerMin = weightBudgetPerMin > 0 ? weightBudgetPerMin : 4500;
    }

    @Override
    public Map<String, SpotTicker> fetchAllUsdtSpotTickers() {
        if (isRateBudgetGuarded()) {
            return Map.of();
        }
        try {
            URI uri = URI.create(baseUrl + "/ticker/24hr");
            HttpResponsePayload response = safeHttpClient.get(
                SOURCE_KEY,
                uri,
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_TICKER_PAYLOAD_BYTES
            );
            recordWeightHeader(response.responseHeaders());
            if (handleThrottleOrError(response, "ticker/24hr")) {
                return Map.of();
            }
            return parseSpotTickers(response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("Binance ticker/24hr fetch failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return Map.of();
        }
    }

    @Override
    public List<OhlcvCandle> fetchKlines(
        String symbol,
        String binancePair,
        RadarTimeframe timeframe,
        int limit
    ) {
        if (binancePair == null || binancePair.isBlank() || timeframe == null || limit <= 0) {
            return List.of();
        }
        if (isRateBudgetGuarded()) {
            return List.of();
        }
        int boundedLimit = Math.min(limit, 500);
        try {
            URI uri = URI.create(
                baseUrl + "/klines?symbol=" + binancePair.trim().toUpperCase(Locale.ROOT)
                    + "&interval=" + timeframe.code()
                    + "&limit=" + boundedLimit
            );
            HttpResponsePayload response = safeHttpClient.get(
                SOURCE_KEY,
                uri,
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_KLINE_PAYLOAD_BYTES
            );
            recordWeightHeader(response.responseHeaders());
            if (handleThrottleOrError(response, "klines:" + binancePair)) {
                return List.of();
            }
            return parseKlines(symbol.trim().toUpperCase(Locale.ROOT), timeframe, response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("Binance klines fetch failed for {}: {}",
                textSanitizer.sanitizeForLog(binancePair),
                textSanitizer.sanitizeForLog(ex.getMessage()));
            return List.of();
        }
    }

    @Override
    public int lastObservedUsedWeight1m() {
        return lastUsedWeight1m.get();
    }

    private boolean isRateBudgetGuarded() {
        Instant now = Instant.now(clock);
        if (now.isBefore(cooldownUntil.get())) {
            return true;
        }
        if (lastUsedWeight1m.get() >= weightBudgetPerMin) {
            log.warn("Binance internal weight budget reached ({}/{}); pausing cycle calls",
                lastUsedWeight1m.get(), weightBudgetPerMin);
            return true;
        }
        return false;
    }

    private void recordWeightHeader(Map<String, String> headers) {
        if (headers == null) {
            return;
        }
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if ("X-MBX-USED-WEIGHT-1M".equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                try {
                    lastUsedWeight1m.set(Integer.parseInt(e.getValue().trim()));
                } catch (NumberFormatException ignored) {
                    // ignore malformed upstream weight header
                }
            }
        }
    }

    private boolean handleThrottleOrError(HttpResponsePayload response, String op) {
        int status = response.statusCode();
        if (status == 429 || status == 418) {
            long retryAfterSecs = parseRetryAfterSeconds(response.responseHeaders(), 60L);
            cooldownUntil.set(Instant.now(clock).plusSeconds(retryAfterSecs));
            log.warn("Binance {} throttled (HTTP {}); cooling down for {}s", op, status, retryAfterSecs);
            return true;
        }
        if (status != 200) {
            log.warn("Binance {} returned HTTP {}", op, status);
            return true;
        }
        return false;
    }

    private long parseRetryAfterSeconds(Map<String, String> headers, long fallbackSeconds) {
        if (headers == null) {
            return fallbackSeconds;
        }
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if ("Retry-After".equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                try {
                    return Math.max(1L, Long.parseLong(e.getValue().trim()));
                } catch (NumberFormatException ignored) {
                    return fallbackSeconds;
                }
            }
        }
        return fallbackSeconds;
    }

    private Map<String, SpotTicker> parseSpotTickers(byte[] body, Instant now) {
        if (body == null || body.length == 0) {
            return Map.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        if (root == null || !root.isArray()) {
            return Map.of();
        }
        Map<String, SpotTicker> map = new LinkedHashMap<>();
        for (JsonNode item : root) {
            String pair = readString(item, "symbol");
            if (!pair.endsWith("USDT") || pair.length() <= 4) {
                continue;
            }
            String base = pair.substring(0, pair.length() - 4);
            BigDecimal lastPrice = readDecimal(item, "lastPrice");
            BigDecimal quoteVolume = readDecimal(item, "quoteVolume");
            BigDecimal pct24h = readDecimal(item, "priceChangePercent");
            if (lastPrice == null || lastPrice.signum() <= 0) {
                continue;
            }
            map.put(base, new SpotTicker(
                pair,
                base,
                lastPrice.setScale(8, RoundingMode.HALF_EVEN),
                quoteVolume != null && quoteVolume.signum() >= 0
                    ? quoteVolume.setScale(8, RoundingMode.HALF_EVEN)
                    : BigDecimal.ZERO,
                pct24h != null ? pct24h.setScale(4, RoundingMode.HALF_EVEN) : null,
                now
            ));
        }
        return Map.copyOf(map);
    }

    private List<OhlcvCandle> parseKlines(String symbol, RadarTimeframe tf, byte[] body, Instant now) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        if (root == null || !root.isArray()) {
            return List.of();
        }
        List<OhlcvCandle> candles = new ArrayList<>();
        for (JsonNode arr : root) {
            if (!arr.isArray() || arr.size() < 8) {
                continue;
            }
            long openMs = arr.get(0).longValue(0L);
            long closeMs = arr.get(6).longValue(0L);
            BigDecimal open = parseDecimalNode(arr.get(1));
            BigDecimal high = parseDecimalNode(arr.get(2));
            BigDecimal low = parseDecimalNode(arr.get(3));
            BigDecimal close = parseDecimalNode(arr.get(4));
            BigDecimal volBase = parseDecimalNode(arr.get(5));
            BigDecimal volQuote = parseDecimalNode(arr.get(7));
            if (open == null || high == null || low == null || close == null) {
                continue;
            }
            Instant openTime = Instant.ofEpochMilli(openMs);
            Instant closeTime = closeMs > openMs ? Instant.ofEpochMilli(closeMs) : openTime.plus(tf.duration());
            boolean closed = !closeTime.isAfter(now);
            candles.add(new OhlcvCandle(
                symbol,
                tf,
                openTime,
                closeTime,
                open.setScale(8, RoundingMode.HALF_EVEN),
                high.setScale(8, RoundingMode.HALF_EVEN),
                low.setScale(8, RoundingMode.HALF_EVEN),
                close.setScale(8, RoundingMode.HALF_EVEN),
                volBase != null ? volBase.setScale(8, RoundingMode.HALF_EVEN) : BigDecimal.ZERO,
                volQuote != null ? volQuote.setScale(8, RoundingMode.HALF_EVEN) : BigDecimal.ZERO,
                closed,
                "BINANCE",
                now
            ));
        }
        return List.copyOf(candles);
    }

    private String readString(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return child == null || child.isNull() ? "" : child.asString("").trim();
    }

    private BigDecimal readDecimal(JsonNode node, String field) {
        return parseDecimalNode(node.get(field));
    }

    private BigDecimal parseDecimalNode(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        String raw = node.asString("").trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
