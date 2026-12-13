package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalEconomicEventRecord;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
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
 * Nasdaq public calendar adapter (api.nasdaq.com, polite 1 req/2s, dedicated CircuitBreaker for 403/429).
 */
@Component
public class NasdaqCalendarAdapter {

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_PAYLOAD_BYTES = 2 * 1024 * 1024;

    private final SafeHttpClientPort httpClient;
    private final StocksProvidersProperties properties;
    private final TextSanitizerPort textSanitizer;
    private final JsonMapper jsonMapper;
    private final CircuitBreaker circuitBreaker;
    private final RateLimiter rateLimiter;

    public NasdaqCalendarAdapter(
        SafeHttpClientPort httpClient,
        StocksProvidersProperties properties,
        TextSanitizerPort textSanitizer,
        JsonMapper jsonMapper
    ) {
        this.httpClient = httpClient;
        this.properties = properties;
        this.textSanitizer = textSanitizer;
        this.jsonMapper = jsonMapper;
        this.circuitBreaker = CircuitBreaker.of(
            "nasdaqCalendar",
            CircuitBreakerConfig.custom()
                .slidingWindowSize(8)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(90))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build()
        );
        this.rateLimiter = RateLimiter.of(
            "nasdaqCalendar",
            RateLimiterConfig.custom()
                .limitForPeriod(1)
                .limitRefreshPeriod(Duration.ofSeconds(2))
                .timeoutDuration(Duration.ofSeconds(3))
                .build()
        );
    }

    public CircuitBreaker.State circuitBreakerState() {
        return circuitBreaker.getState();
    }

    public List<ExternalEconomicEventRecord> fetchEconomicEvents(LocalDate date) {
        return circuitBreaker.executeSupplier(() -> RateLimiter.decorateSupplier(rateLimiter, () -> {
            URI uri = URI.create(properties.nasdaqBaseUrl() + "/api/calendar/economicevents?date=" + date);
            HttpResponsePayload resp = httpClient.get(
                "nasdaqCalendar",
                uri,
                Map.of("Accept", "application/json"),
                READ_TIMEOUT,
                MAX_PAYLOAD_BYTES
            );
            verifyStatus(resp);

            JsonNode rows = jsonMapper.readTree(resp.body()).path("data").path("rows");
            if (!rows.isArray()) {
                return List.<ExternalEconomicEventRecord>of();
            }

            List<ExternalEconomicEventRecord> events = new ArrayList<>();
            for (JsonNode row : rows) {
                String country = row.path("country").asText("United States");
                if (!country.toLowerCase(Locale.ROOT).contains("united states") && !"US".equalsIgnoreCase(country)) {
                    continue;
                }
                String name = textSanitizer.toStrictPlainText(row.path("eventName").asText(""), 200);
                if (name.isBlank()) {
                    continue;
                }
                String actual = cleanBlank(row.path("actual").asText(""));
                String forecast = cleanBlank(row.path("consensus").asText(""));
                String previous = cleanBlank(row.path("previous").asText(""));
                boolean released = actual != null;
                short importance = inferImportance(name);
                Instant scheduledAt = ZonedDateTime.of(date, LocalTime.of(8, 30), StocksConstants.NY_ZONE).toInstant();
                String key = ("NASDAQ:" + date + ":" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"));
                if (key.length() > 128) {
                    key = key.substring(0, 128);
                }
                events.add(new ExternalEconomicEventRecord(
                    key,
                    name,
                    inferCategory(name),
                    date,
                    scheduledAt,
                    importance,
                    released,
                    actual,
                    forecast,
                    previous,
                    "NASDAQ"
                ));
            }
            return List.copyOf(events);
        }).get());
    }

    private void verifyStatus(HttpResponsePayload response) {
        int code = response.statusCode();
        if (code == 403 || code == 429) {
            throw new ProviderHttpException(
                "NASDAQ_PUBLIC",
                code,
                YahooFinanceBatchAdapter.parseRetryAfter(response.responseHeaders()),
                "Nasdaq calendar returned HTTP " + code
            );
        }
        if (code < 200 || code >= 300) {
            throw new ProviderHttpException("NASDAQ_PUBLIC", code, 0L, "Nasdaq HTTP error " + code);
        }
    }

    private String cleanBlank(String raw) {
        if (raw == null || raw.isBlank() || "--".equals(raw.trim()) || "N/A".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        return textSanitizer.toStrictPlainText(raw, 48);
    }

    private short inferImportance(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("cpi") || lower.contains("payroll") || lower.contains("fomc")
            || lower.contains("fed") || lower.contains("gdp") || lower.contains("pce")) {
            return 3;
        }
        if (lower.contains("unemployment") || lower.contains("retail") || lower.contains("ppi") || lower.contains("pmi")) {
            return 2;
        }
        return 1;
    }

    private String inferCategory(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("cpi") || lower.contains("pce") || lower.contains("ppi")) return "INFLATION";
        if (lower.contains("payroll") || lower.contains("job") || lower.contains("unemployment")) return "EMPLOYMENT";
        if (lower.contains("fomc") || lower.contains("fed") || lower.contains("rate")) return "INTEREST_RATES";
        if (lower.contains("gdp")) return "GDP";
        return "MACRO";
    }
}
