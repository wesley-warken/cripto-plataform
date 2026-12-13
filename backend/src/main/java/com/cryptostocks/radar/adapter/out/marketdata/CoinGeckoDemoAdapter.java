package com.cryptostocks.radar.adapter.out.marketdata;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.CoinGeckoMarketPort;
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
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 * CoinGecko Demo API adapter adhering strictly to the 7,200 req/month Radar budget
 * (within the 7,920/10,000 = 79.2% platform ceiling), adaptive backoff at 75%,
 * keyless 30-min mode when COINGECKO_DEMO_API_KEY is absent, and HTTP 429 Retry-After respect.
 */
@Component
public class CoinGeckoDemoAdapter implements CoinGeckoMarketPort {

    private static final Logger log = LoggerFactory.getLogger(CoinGeckoDemoAdapter.class);
    private static final String SOURCE_KEY = "coingecko";
    private static final String DEFAULT_BASE_URL = "https://api.coingecko.com/api/v3";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;
    private static final Set<String> KNOWN_STABLECOINS = Set.of(
        "USDT", "USDC", "PYUSD", "DAI", "FDUSD", "TUSD", "USDE", "USDD", "FRAX", "BUSD", "USDP", "RLUSD", "GUSD"
    );

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String baseUrl;
    private final String demoApiKey;
    private final int monthlyBudget;

    private final AtomicReference<YearMonth> trackedMonth = new AtomicReference<>();
    private final AtomicInteger monthlyRequests = new AtomicInteger(0);
    private final AtomicReference<Instant> cooldownUntil = new AtomicReference<>(Instant.EPOCH);
    private final AtomicReference<Instant> lastMarketsCallAt = new AtomicReference<>(Instant.EPOCH);

    @Autowired
    public CoinGeckoDemoAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        @Value("${app.external.coingecko-demo-api-key:}") String demoApiKey,
        @Value("${app.radar.coingecko-monthly-budget:7200}") int monthlyBudget
    ) {
        this(safeHttpClient, jsonMapper, textSanitizer, clock, DEFAULT_BASE_URL, demoApiKey, monthlyBudget);
    }

    public CoinGeckoDemoAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        String baseUrl,
        String demoApiKey,
        int monthlyBudget
    ) {
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
        this.baseUrl = baseUrl;
        this.demoApiKey = demoApiKey == null ? "" : demoApiKey.trim();
        this.monthlyBudget = monthlyBudget > 0 ? monthlyBudget : 7200;
        this.trackedMonth.set(YearMonth.now(clock.withZone(ZoneOffset.UTC)));
    }

    @Override
    public List<CoinGeckoMarketCoin> fetchTop250Markets() {
        if (!canExecuteRequest(false)) {
            return List.of();
        }
        Instant now = Instant.now(clock);
        Duration minCadence = resolveAdaptiveCadence();
        if (Duration.between(lastMarketsCallAt.get(), now).compareTo(minCadence) < 0) {
            return List.of();
        }
        try {
            URI uri = URI.create(
                baseUrl + "/coins/markets?vs_currency=usd&order=market_cap_desc&per_page=250&page=1&sparkline=false"
            );
            HttpResponsePayload response = executeGet(uri);
            if (response == null || response.statusCode() != 200) {
                return List.of();
            }
            lastMarketsCallAt.set(now);
            return parseMarkets(response.body(), now);
        } catch (RuntimeException ex) {
            log.warn("CoinGecko /coins/markets failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return List.of();
        }
    }

    @Override
    public Optional<GlobalCryptoStats> fetchGlobalStats() {
        if (!canExecuteRequest(false)) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(baseUrl + "/global");
            HttpResponsePayload response = executeGet(uri);
            if (response == null || response.statusCode() != 200) {
                return Optional.empty();
            }
            return parseGlobalStats(response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("CoinGecko /global failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return Optional.empty();
        }
    }

    @Override
    public List<OhlcvCandle> fetchFallbackDailyOhlc(String symbol, String coingeckoId, int days) {
        if (coingeckoId == null || coingeckoId.isBlank() || demoApiKey.isBlank()) {
            // Keyless mode suspends optional OHLC fallback to conserve quota
            return List.of();
        }
        if (!canExecuteRequest(true)) {
            return List.of();
        }
        try {
            int safeDays = days <= 30 ? 30 : 90;
            URI uri = URI.create(baseUrl + "/coins/" + coingeckoId.trim() + "/ohlc?vs_currency=usd&days=" + safeDays);
            HttpResponsePayload response = executeGet(uri);
            if (response == null || response.statusCode() != 200) {
                return List.of();
            }
            return parseOhlc(symbol.trim().toUpperCase(Locale.ROOT), response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("CoinGecko fallback OHLC failed for {}: {}",
                textSanitizer.sanitizeForLog(symbol),
                textSanitizer.sanitizeForLog(ex.getMessage()));
            return List.of();
        }
    }

    @Override
    public int currentMonthlyRequestCount() {
        rolloverMonthIfNeeded();
        return monthlyRequests.get();
    }

    public static boolean isKnownStablecoin(String symbol) {
        return symbol != null && KNOWN_STABLECOINS.contains(symbol.trim().toUpperCase(Locale.ROOT));
    }

    private HttpResponsePayload executeGet(URI uri) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json");
        if (!demoApiKey.isBlank()) {
            headers.put("x-cg-demo-api-key", demoApiKey);
        }
        monthlyRequests.incrementAndGet();
        HttpResponsePayload response = safeHttpClient.get(SOURCE_KEY, uri, headers, READ_TIMEOUT, MAX_PAYLOAD_BYTES);
        if (response.statusCode() == 429) {
            long retrySecs = parseRetryAfterSeconds(response.responseHeaders(), 120L);
            cooldownUntil.set(Instant.now(clock).plusSeconds(retrySecs));
            log.warn("CoinGecko rate limited (HTTP 429); cooling down for {}s", retrySecs);
        }
        return response;
    }

    private boolean canExecuteRequest(boolean optionalFallback) {
        rolloverMonthIfNeeded();
        Instant now = Instant.now(clock);
        if (now.isBefore(cooldownUntil.get())) {
            return false;
        }
        int used = monthlyRequests.get();
        if (used >= monthlyBudget) {
            log.warn("CoinGecko monthly Radar budget exhausted ({}/{})", used, monthlyBudget);
            return false;
        }
        if (optionalFallback && used >= (monthlyBudget * 75) / 100) {
            return false;
        }
        return true;
    }

    private Duration resolveAdaptiveCadence() {
        if (demoApiKey.isBlank()) {
            return Duration.ofMinutes(30);
        }
        int used = monthlyRequests.get();
        if (used >= (monthlyBudget * 75) / 100) {
            return Duration.ofMinutes(25);
        }
        return Duration.ofMinutes(14);
    }

    private void rolloverMonthIfNeeded() {
        YearMonth current = YearMonth.now(clock.withZone(ZoneOffset.UTC));
        YearMonth previous = trackedMonth.get();
        if (!current.equals(previous) && trackedMonth.compareAndSet(previous, current)) {
            monthlyRequests.set(0);
        }
    }

    private long parseRetryAfterSeconds(Map<String, String> headers, long fallback) {
        if (headers == null) {
            return fallback;
        }
        for (Map.Entry<String, String> e : headers.entrySet()) {
            if ("Retry-After".equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                try {
                    return Math.max(1L, Long.parseLong(e.getValue().trim()));
                } catch (NumberFormatException ignored) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    private List<CoinGeckoMarketCoin> parseMarkets(byte[] body, Instant now) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        if (root == null || !root.isArray()) {
            return List.of();
        }
        List<CoinGeckoMarketCoin> coins = new ArrayList<>();
        int fallbackRank = 1;
        for (JsonNode item : root) {
            String id = readString(item, "id");
            String sym = readString(item, "symbol").toUpperCase(Locale.ROOT);
            String name = readString(item, "name");
            if (id.isBlank() || sym.isBlank() || !sym.matches("^[A-Z0-9]{1,20}$")) {
                continue;
            }
            BigDecimal price = readDecimal(item, "current_price");
            BigDecimal mcap = readDecimal(item, "market_cap");
            BigDecimal vol = readDecimal(item, "total_volume");
            BigDecimal pct24h = readDecimal(item, "price_change_percentage_24h");
            JsonNode rankNode = item.get("market_cap_rank");
            int rank = (rankNode != null && rankNode.isNumber() && rankNode.intValue(0) >= 1)
                ? rankNode.intValue(fallbackRank)
                : fallbackRank;
            fallbackRank++;
            if (price == null || price.signum() < 0) {
                continue;
            }
            coins.add(new CoinGeckoMarketCoin(
                id,
                sym,
                name.isBlank() ? sym : textSanitizer.toStrictPlainText(name, 120),
                rank,
                price.setScale(8, RoundingMode.HALF_EVEN),
                mcap != null && mcap.signum() >= 0 ? mcap.setScale(8, RoundingMode.HALF_EVEN) : BigDecimal.ZERO,
                vol != null && vol.signum() >= 0 ? vol.setScale(8, RoundingMode.HALF_EVEN) : BigDecimal.ZERO,
                pct24h != null ? pct24h.setScale(4, RoundingMode.HALF_EVEN) : null,
                isKnownStablecoin(sym),
                now
            ));
        }
        return List.copyOf(coins);
    }

    private Optional<GlobalCryptoStats> parseGlobalStats(byte[] body, Instant now) {
        if (body == null || body.length == 0) {
            return Optional.empty();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode data = root != null ? root.get("data") : null;
        if (data == null || data.isNull()) {
            return Optional.empty();
        }
        JsonNode pctMap = data.get("market_cap_percentage");
        BigDecimal btcDom = pctMap != null ? readDecimal(pctMap, "btc") : null;
        if (btcDom == null) {
            return Optional.empty();
        }
        BigDecimal mcapChange24h = readDecimal(data, "market_cap_change_percentage_24h_usd");
        return Optional.of(new GlobalCryptoStats(
            btcDom.setScale(4, RoundingMode.HALF_EVEN),
            mcapChange24h != null ? mcapChange24h.setScale(4, RoundingMode.HALF_EVEN) : null,
            now
        ));
    }

    private List<OhlcvCandle> parseOhlc(String symbol, byte[] body, Instant now) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        if (root == null || !root.isArray()) {
            return List.of();
        }
        List<OhlcvCandle> candles = new ArrayList<>();
        for (JsonNode arr : root) {
            if (!arr.isArray() || arr.size() < 5) {
                continue;
            }
            Instant openTime = Instant.ofEpochMilli(arr.get(0).longValue(0L));
            BigDecimal open = parseDecimalNode(arr.get(1));
            BigDecimal high = parseDecimalNode(arr.get(2));
            BigDecimal low = parseDecimalNode(arr.get(3));
            BigDecimal close = parseDecimalNode(arr.get(4));
            if (open == null || high == null || low == null || close == null) {
                continue;
            }
            BigDecimal safeHigh = high.max(open).max(close);
            BigDecimal safeLow = low.min(open).min(close);
            Instant closeTime = openTime.plus(RadarTimeframe.D1.duration());
            candles.add(new OhlcvCandle(
                symbol,
                RadarTimeframe.D1,
                openTime,
                closeTime,
                open.setScale(8, RoundingMode.HALF_EVEN),
                safeHigh.setScale(8, RoundingMode.HALF_EVEN),
                safeLow.setScale(8, RoundingMode.HALF_EVEN),
                close.setScale(8, RoundingMode.HALF_EVEN),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                !closeTime.isAfter(now),
                "COINGECKO",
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
