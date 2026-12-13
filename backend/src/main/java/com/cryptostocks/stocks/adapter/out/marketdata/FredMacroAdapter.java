package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalEconomicEventRecord;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * FRED official Federal Reserve Economic Data adapter (<= 120 req/min).
 * Serves as official macro calendar & US index fallback when Nasdaq/Yahoo return 403/429.
 */
@Component
public class FredMacroAdapter {

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_PAYLOAD_BYTES = 2 * 1024 * 1024;

    private final SafeHttpClientPort httpClient;
    private final StocksProvidersProperties properties;
    private final TextSanitizerPort textSanitizer;
    private final JsonMapper jsonMapper;
    private final RateLimiter rateLimiter;

    public FredMacroAdapter(
        SafeHttpClientPort httpClient,
        StocksProvidersProperties properties,
        TextSanitizerPort textSanitizer,
        JsonMapper jsonMapper
    ) {
        this.httpClient = httpClient;
        this.properties = properties;
        this.textSanitizer = textSanitizer;
        this.jsonMapper = jsonMapper;
        this.rateLimiter = RateLimiter.of(
            "fredMacro",
            RateLimiterConfig.custom()
                .limitForPeriod(110)
                .limitRefreshPeriod(Duration.ofMinutes(1))
                .timeoutDuration(Duration.ofSeconds(1))
                .build()
        );
    }

    public boolean isConfigured() {
        return properties.fredApiKey() != null && !properties.fredApiKey().isBlank();
    }

    public List<ExternalEconomicEventRecord> fetchReleaseDates(LocalDate date) {
        if (!isConfigured()) {
            return List.of();
        }
        URI uri = URI.create(properties.fredBaseUrl() + "/releases/dates?realtime_start=" + date
            + "&realtime_end=" + date + "&api_key=" + properties.fredApiKey() + "&file_type=json");

        HttpResponsePayload resp = RateLimiter.decorateSupplier(
            rateLimiter,
            () -> httpClient.get("fredMacro", uri, Map.of("Accept", "application/json"), READ_TIMEOUT, MAX_PAYLOAD_BYTES)
        ).get();
        if (resp.statusCode() == 403 || resp.statusCode() == 429) {
            throw new ProviderHttpException("FRED_FALLBACK", resp.statusCode(), 60L, "FRED HTTP " + resp.statusCode());
        }
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new ProviderHttpException("FRED_FALLBACK", resp.statusCode(), 0L, "FRED HTTP error " + resp.statusCode());
        }

        JsonNode releases = jsonMapper.readTree(resp.body()).path("release_dates");
        if (!releases.isArray()) {
            return List.of();
        }

        List<ExternalEconomicEventRecord> events = new ArrayList<>();
        for (JsonNode item : releases) {
            String name = textSanitizer.toStrictPlainText(item.path("release_name").asText(""), 200);
            if (name.isBlank()) {
                continue;
            }
            String relDateStr = item.path("date").asText(date.toString());
            LocalDate eventDate = LocalDate.parse(relDateStr.substring(0, 10));
            Instant scheduled = ZonedDateTime.of(eventDate, LocalTime.of(8, 30), StocksConstants.NY_ZONE).toInstant();
            String key = "FRED:" + eventDate + ":" + item.path("release_id").asText(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"));
            if (key.length() > 128) {
                key = key.substring(0, 128);
            }
            events.add(new ExternalEconomicEventRecord(
                key,
                name,
                "MACRO",
                eventDate,
                scheduled,
                (short) 2,
                false,
                null,
                null,
                null,
                "FRED"
            ));
        }
        return List.copyOf(events);
    }
}
