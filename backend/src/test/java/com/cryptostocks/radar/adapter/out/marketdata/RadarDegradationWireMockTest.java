package com.cryptostocks.radar.adapter.out.marketdata;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort.SpotTicker;
import com.cryptostocks.radar.application.port.out.MacroIndicatorRepositoryPort;
import com.cryptostocks.radar.application.service.MacroHeaderService;
import com.cryptostocks.radar.adapter.out.indicator.Ta4jDecimalIndicatorAdapter;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.json.JsonMapper;

/**
 * WireMock 3.13.2 graceful degradation, Retry-After cooldown, and failover integration test:
 * - Isolated macro degradation: GOLD_TREND degrades to STALE preserving previous value while other 3 stay FRESH
 * - Yahoo GC=F 503 failover to Binance PAXGUSDT 24/7 gold proxy
 * - Binance 429 + Retry-After cooldown & X-MBX-USED-WEIGHT-1M budget guard.
 */
class RadarDegradationWireMockTest {

    private static final Instant NOW = Instant.parse("2026-11-26T18:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private WireMockServer wireMock;
    private SafeHttpClientPort wireMockHttpClient;
    private JsonMapper jsonMapper;
    private TextSanitizerPort sanitizer;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();
        jsonMapper = JsonMapper.builder().build();

        HttpClient jdkClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        wireMockHttpClient = new SafeHttpClientPort() {
            @Override
            public HttpResponsePayload get(
                String sourceKey, URI targetUri, Map<String, String> headers, Duration readTimeout, int maxPayloadBytes
            ) {
                try {
                    HttpRequest.Builder req = HttpRequest.newBuilder(targetUri).GET().timeout(readTimeout);
                    if (headers != null) {
                        headers.forEach(req::header);
                    }
                    HttpResponse<byte[]> resp = jdkClient.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
                    Map<String, String> flat = new LinkedHashMap<>();
                    resp.headers().map().forEach((k, v) -> {
                        if (!v.isEmpty()) {
                            flat.put(k, String.join(", ", v));
                        }
                    });
                    return new HttpResponsePayload(resp.statusCode(), resp.body(), flat, null, null);
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }

            @Override
            public void assertAllowedExternalLink(String candidateUrl) {}
        };

        sanitizer = new TextSanitizerPort() {
            @Override public String toStrictPlainText(String rawInput, int maxLength) { return rawInput == null ? "" : rawInput; }
            @Override public String sanitizeForLog(String rawValue) { return rawValue == null ? "" : rawValue; }
            @Override public String sanitizeExternalHttpsUrl(String rawUrl) { return rawUrl; }
            @Override public String enforceNonAdvisoryTone(String text) { return text; }
        };
    }

    @AfterEach
    void tearDown() {
        if (wireMock != null) {
            wireMock.stop();
        }
    }

    @Test
    @DisplayName("Isolated macro failure marks only GOLD_TREND as STALE preserving last valid value while other 3 stay FRESH")
    void shouldIsolateMacroIndicatorFailureAndPreserveStaleValue() {
        String base = wireMock.baseUrl();

        wireMock.stubFor(get(urlPathEqualTo("/fng/"))
            .willReturn(aResponse().withStatus(200).withBody("""
                {"data":[{"value":"64","value_classification":"Greed","timestamp":"1764180000"}]}
                """)));

        wireMock.stubFor(get(urlPathEqualTo("/api/v3/global"))
            .willReturn(aResponse().withStatus(200).withBody("""
                {"data":{"market_cap_percentage":{"btc":57.42},"market_cap_change_percentage_24h_usd":1.25}}
                """)));

        wireMock.stubFor(get(urlPathEqualTo("/v8/finance/chart/DX-Y.NYB"))
            .willReturn(aResponse().withStatus(200).withBody("""
                {"chart":{"result":[{"indicators":{"quote":[{"close":[103.5,103.8,104.1,104.25]}]}}]}}
                """)));

        // Gold fails on both Yahoo and Binance PAXGUSDT -> must preserve prior reading as STALE
        wireMock.stubFor(get(urlPathEqualTo("/v8/finance/chart/GC=F"))
            .willReturn(aResponse().withStatus(503)));
        wireMock.stubFor(get(urlPathEqualTo("/api/v3/klines"))
            .willReturn(aResponse().withStatus(429).withHeader("Retry-After", "60")));

        BinancePublicAdapter binance = new BinancePublicAdapter(wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/api/v3", 4500);
        CoinGeckoDemoAdapter cg = new CoinGeckoDemoAdapter(wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/api/v3", "demo-key", 7200);
        AlternativeMeAdapter altMe = new AlternativeMeAdapter(wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/fng/?limit=2");
        YahooMacroAdapter yahoo = new YahooMacroAdapter(wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/v8/finance/chart/", base + "/v8/finance/chart/");
        FredMacroAdapter fred = new FredMacroAdapter(wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/fred", "");
        CompositeMacroDataSourceAdapter macroSource = new CompositeMacroDataSourceAdapter(altMe, yahoo, fred, binance, FIXED_CLOCK);

        InMemoryMacroRepo repo = new InMemoryMacroRepo();
        Instant priorAsOf = NOW.minusSeconds(1800);
        repo.save(new MacroIndicator(
            MacroIndicatorKey.GOLD_TREND, "Tendência do Ouro",
            new BigDecimal("2640.50000000"), "USD_OZ", "ALTA", new BigDecimal("0.4000"),
            RadarFreshnessStatus.FRESH, "YAHOO_FINANCE", priorAsOf, priorAsOf, null
        ));

        List<Object> published = new ArrayList<>();
        MacroHeaderService service = new MacroHeaderService(
            repo, macroSource, cg, new Ta4jDecimalIndicatorAdapter(),
            published::add, TransactionOperations.withoutTransaction(), new NoOpCacheManager(), FIXED_CLOCK
        );

        List<MacroIndicator> result = service.refreshAllMacroIndicators();
        assertThat(result).hasSize(4);

        Map<MacroIndicatorKey, MacroIndicator> byKey = new EnumMap<>(MacroIndicatorKey.class);
        result.forEach(i -> byKey.put(i.indicatorKey(), i));

        assertThat(byKey.get(MacroIndicatorKey.BTC_DAILY_SENTIMENT).status()).isEqualTo(RadarFreshnessStatus.FRESH);
        assertThat(byKey.get(MacroIndicatorKey.BTC_DAILY_SENTIMENT).classification()).isEqualTo("GANANCIA");
        assertThat(byKey.get(MacroIndicatorKey.BTC_DOMINANCE).status()).isEqualTo(RadarFreshnessStatus.FRESH);
        assertThat(byKey.get(MacroIndicatorKey.USD_TREND).status()).isEqualTo(RadarFreshnessStatus.FRESH);

        MacroIndicator gold = byKey.get(MacroIndicatorKey.GOLD_TREND);
        assertThat(gold.status()).isEqualTo(RadarFreshnessStatus.STALE);
        assertThat(gold.numericValue()).isEqualByComparingTo("2640.50000000");
        assertThat(gold.sourceAsOf()).isEqualTo(priorAsOf);
        assertThat(published).hasSize(1);
    }

    @Test
    @DisplayName("Binance adapter respects HTTP 429 Retry-After cooldown and X-MBX-USED-WEIGHT-1M 4500 ceiling")
    void shouldRespectBinanceRateLimitAndWeightBudget() {
        String base = wireMock.baseUrl();
        wireMock.stubFor(get(urlPathEqualTo("/api/v3/ticker/24hr"))
            .willReturn(aResponse()
                .withStatus(429)
                .withHeader("Retry-After", "60")
                .withHeader("X-MBX-USED-WEIGHT-1M", "4600")));

        BinancePublicAdapter binance = new BinancePublicAdapter(
            wireMockHttpClient, jsonMapper, sanitizer, FIXED_CLOCK, base + "/api/v3", 4500
        );

        Map<String, SpotTicker> first = binance.fetchAllUsdtSpotTickers();
        assertThat(first).isEmpty();
        assertThat(binance.lastObservedUsedWeight1m()).isEqualTo(4600);

        // Second call during cooldown must be short-circuited without hitting WireMock again
        Map<String, SpotTicker> second = binance.fetchAllUsdtSpotTickers();
        assertThat(second).isEmpty();
        wireMock.verify(1, getRequestedFor(urlPathEqualTo("/api/v3/ticker/24hr")));
    }

    private static final class InMemoryMacroRepo implements MacroIndicatorRepositoryPort {
        private final Map<MacroIndicatorKey, MacroIndicator> store = new EnumMap<>(MacroIndicatorKey.class);

        @Override
        public List<MacroIndicator> findAllOrdered() {
            return List.copyOf(store.values());
        }

        @Override
        public Optional<MacroIndicator> findByKey(MacroIndicatorKey key) {
            return Optional.ofNullable(store.get(key));
        }

        @Override
        public MacroIndicator save(MacroIndicator indicator) {
            store.put(indicator.indicatorKey(), indicator);
            return indicator;
        }

        @Override
        public void recordHistory(
            MacroIndicatorKey key, Instant observedAt, BigDecimal numericValue,
            String classification, String sourceProvider
        ) {}
    }
}
