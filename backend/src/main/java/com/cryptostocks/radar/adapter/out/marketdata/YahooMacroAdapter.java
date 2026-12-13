package com.cryptostocks.radar.adapter.out.marketdata;

import com.cryptostocks.radar.application.port.out.MacroDataSourcePort.MacroSeriesReading;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Yahoo Finance v8 chart adapter for DX-Y.NYB (USD Index) and GC=F (Gold),
 * using allowlisted query1/query2 hosts through SafeHttpClientPort.
 */
@Component
public class YahooMacroAdapter {

    private static final Logger log = LoggerFactory.getLogger(YahooMacroAdapter.class);
    private static final String SOURCE_KEY = "yahoo-macro";
    private static final String DEFAULT_PRIMARY_BASE = "https://query1.finance.yahoo.com/v8/finance/chart/";
    private static final String DEFAULT_SECONDARY_BASE = "https://query2.finance.yahoo.com/v8/finance/chart/";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 1_000_000;
    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String primaryBaseUrl;
    private final String secondaryBaseUrl;

    @Autowired
    public YahooMacroAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock
    ) {
        this(safeHttpClient, jsonMapper, textSanitizer, clock, DEFAULT_PRIMARY_BASE, DEFAULT_SECONDARY_BASE);
    }

    public YahooMacroAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        String primaryBaseUrl,
        String secondaryBaseUrl
    ) {
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
        this.primaryBaseUrl = primaryBaseUrl;
        this.secondaryBaseUrl = secondaryBaseUrl;
    }

    public Optional<MacroSeriesReading> fetchDailySeries(String yahooTicker) {
        Optional<MacroSeriesReading> primary = fetchFromBase(primaryBaseUrl, yahooTicker);
        if (primary.isPresent()) {
            return primary;
        }
        if (secondaryBaseUrl != null && !secondaryBaseUrl.isBlank() && !secondaryBaseUrl.equals(primaryBaseUrl)) {
            return fetchFromBase(secondaryBaseUrl, yahooTicker);
        }
        return Optional.empty();
    }

    private Optional<MacroSeriesReading> fetchFromBase(String base, String ticker) {
        try {
            URI uri = URI.create(base + ticker + "?interval=1d&range=3mo");
            HttpResponsePayload response = safeHttpClient.get(
                SOURCE_KEY,
                uri,
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );
            if (response.statusCode() != 200 || response.body() == null || response.body().length == 0) {
                log.warn("Yahoo macro {} returned HTTP {}", textSanitizer.sanitizeForLog(ticker), response.statusCode());
                return Optional.empty();
            }
            return parseChart(response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("Yahoo macro {} fetch failed: {}",
                textSanitizer.sanitizeForLog(ticker),
                textSanitizer.sanitizeForLog(ex.getMessage()));
            return Optional.empty();
        }
    }

    private Optional<MacroSeriesReading> parseChart(byte[] body, Instant now) {
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode results = root != null && root.get("chart") != null ? root.get("chart").get("result") : null;
        if (results == null || !results.isArray() || results.isEmpty()) {
            return Optional.empty();
        }
        JsonNode first = results.get(0);
        JsonNode quoteArr = first.get("indicators") != null ? first.get("indicators").get("quote") : null;
        if (quoteArr == null || !quoteArr.isArray() || quoteArr.isEmpty()) {
            return Optional.empty();
        }
        JsonNode closesNode = quoteArr.get(0).get("close");
        if (closesNode == null || !closesNode.isArray()) {
            return Optional.empty();
        }
        List<BigDecimal> closes = new ArrayList<>();
        for (JsonNode c : closesNode) {
            if (c != null && !c.isNull()) {
                BigDecimal bd = c.isNumber() ? c.decimalValue() : parseSafeDecimal(c.asString(""));
                if (bd != null && bd.signum() > 0) {
                    closes.add(bd.setScale(8, RoundingMode.HALF_EVEN));
                }
            }
        }
        if (closes.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal latest = closes.get(closes.size() - 1);
        BigDecimal changePct24h = null;
        if (closes.size() >= 2) {
            BigDecimal prev = closes.get(closes.size() - 2);
            if (prev.signum() > 0) {
                changePct24h = latest.subtract(prev, MC)
                    .divide(prev, MC)
                    .multiply(HUNDRED, MC)
                    .setScale(4, RoundingMode.HALF_EVEN);
            }
        }
        return Optional.of(new MacroSeriesReading(latest, changePct24h, List.copyOf(closes), "YAHOO_FINANCE", now));
    }

    private BigDecimal parseSafeDecimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
