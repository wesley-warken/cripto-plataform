package com.cryptostocks.radar.adapter.out.marketdata;

import com.cryptostocks.radar.application.port.out.MacroDataSourcePort.FearGreedReading;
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
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AlternativeMeAdapter {

    private static final Logger log = LoggerFactory.getLogger(AlternativeMeAdapter.class);
    private static final String SOURCE_KEY = "alternativeme";
    private static final String DEFAULT_URL = "https://api.alternative.me/fng/?limit=2";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 256 * 1024;

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final String endpointUrl;

    @Autowired
    public AlternativeMeAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock
    ) {
        this(safeHttpClient, jsonMapper, textSanitizer, clock, DEFAULT_URL);
    }

    public AlternativeMeAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer,
        Clock clock,
        String endpointUrl
    ) {
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
        this.endpointUrl = endpointUrl;
    }

    public Optional<FearGreedReading> fetchLatest() {
        try {
            HttpResponsePayload response = safeHttpClient.get(
                SOURCE_KEY,
                URI.create(endpointUrl),
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );
            if (response.statusCode() != 200 || response.body() == null || response.body().length == 0) {
                log.warn("Alternative.me returned HTTP {}", response.statusCode());
                return Optional.empty();
            }
            JsonNode root = jsonMapper.readTree(new String(response.body(), StandardCharsets.UTF_8));
            JsonNode data = root != null ? root.get("data") : null;
            if (data == null || !data.isArray() || data.isEmpty()) {
                return Optional.empty();
            }
            JsonNode first = data.get(0);
            String rawVal = first.get("value") != null ? first.get("value").asString("").trim() : "";
            if (rawVal.isEmpty()) {
                return Optional.empty();
            }
            BigDecimal value = new BigDecimal(rawVal).setScale(4, RoundingMode.HALF_EVEN);
            String classification = first.get("value_classification") != null
                ? first.get("value_classification").asString("")
                : "";
            long epochSeconds = first.get("timestamp") != null
                ? Long.parseLong(first.get("timestamp").asString("0").trim())
                : 0L;
            Instant observedAt = epochSeconds > 0 ? Instant.ofEpochSecond(epochSeconds) : Instant.now(clock);
            return Optional.of(new FearGreedReading(value, classification, "ALTERNATIVE_ME", observedAt));
        } catch (RuntimeException ex) {
            log.warn("Alternative.me fetch failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return Optional.empty();
        }
    }
}
