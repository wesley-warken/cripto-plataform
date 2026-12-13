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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * FRED fallback adapter for Broad U.S. Dollar Index (DTWEXBGS) via api.stlouisfed.org.
 */
@Component
public class FredMacroAdapter {

    private static final Logger log = LoggerFactory.getLogger(FredMacroAdapter.class);
    private static final String SOURCE_KEY = "fred-macro";
    private static final String DEFAULT_BASE_URL = "https://api.stlouisfed.org/fred/series/observations";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 512 * 1024;
    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String baseUrl;
    private final String apiKey;

    @Autowired
    public FredMacroAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        @Value("${app.external.fred-api-key:}") String apiKey
    ) {
        this(safeHttpClient, jsonMapper, textSanitizer, clock, DEFAULT_BASE_URL, apiKey);
    }

    public FredMacroAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        String baseUrl,
        String apiKey
    ) {
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public Optional<MacroSeriesReading> fetchUsdBroadIndex() {
        if (apiKey.isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(
                baseUrl + "?series_id=DTWEXBGS&file_type=json&sort_order=desc&limit=60&api_key=" + apiKey
            );
            HttpResponsePayload response = safeHttpClient.get(
                SOURCE_KEY,
                uri,
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );
            if (response.statusCode() != 200 || response.body() == null || response.body().length == 0) {
                log.warn("FRED DTWEXBGS returned HTTP {}", response.statusCode());
                return Optional.empty();
            }
            return parseObservations(response.body(), Instant.now(clock));
        } catch (RuntimeException ex) {
            log.warn("FRED DTWEXBGS fetch failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return Optional.empty();
        }
    }

    private Optional<MacroSeriesReading> parseObservations(byte[] body, Instant now) {
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode obs = root != null ? root.get("observations") : null;
        if (obs == null || !obs.isArray()) {
            return Optional.empty();
        }
        List<BigDecimal> descValues = new ArrayList<>();
        for (JsonNode item : obs) {
            JsonNode valNode = item.get("value");
            if (valNode == null || valNode.isNull()) {
                continue;
            }
            String raw = valNode.asString("").trim();
            if (raw.isEmpty() || ".".equals(raw)) {
                continue;
            }
            try {
                BigDecimal bd = new BigDecimal(raw);
                if (bd.signum() > 0) {
                    descValues.add(bd.setScale(8, RoundingMode.HALF_EVEN));
                }
            } catch (NumberFormatException ignored) {
                // skip missing FRED observations
            }
        }
        if (descValues.isEmpty()) {
            return Optional.empty();
        }
        Collections.reverse(descValues);
        BigDecimal latest = descValues.get(descValues.size() - 1);
        BigDecimal changePct24h = null;
        if (descValues.size() >= 2) {
            BigDecimal prev = descValues.get(descValues.size() - 2);
            if (prev.signum() > 0) {
                changePct24h = latest.subtract(prev, MC)
                    .divide(prev, MC)
                    .multiply(HUNDRED, MC)
                    .setScale(4, RoundingMode.HALF_EVEN);
            }
        }
        return Optional.of(new MacroSeriesReading(latest, changePct24h, List.copyOf(descValues), "FRED", now));
    }
}
