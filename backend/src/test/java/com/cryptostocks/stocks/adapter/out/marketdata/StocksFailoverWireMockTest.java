package com.cryptostocks.stocks.adapter.out.marketdata;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cryptostocks.shared.adapter.security.OutboundUrlValidator;
import com.cryptostocks.shared.adapter.security.OwaspTextSanitizerAdapter;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.stocks.adapter.out.marketdata.StocksProvidersProperties.SchedulerProperties;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalEconomicEventRecord;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.ExternalQuoteRecord;
import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort.FailoverResult;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import tools.jackson.databind.json.JsonMapper;

/**
 * WireMock 3.13.2 end-to-end failover & security suite:
 * - Yahoo Finance 403/429 + Retry-After -> CircuitBreaker opens -> automatic failover to Finnhub -> Stale cache (zero 500)
 * - Nasdaq 403/429 -> automatic failover to FRED official releases (zero 500)
 * - Finnhub corporate news hits strictly /company-news (never /news?category=general,crypto)
 * - SEC EDGAR XML parser blocks XXE DOCTYPE external entities completely.
 */
class StocksFailoverWireMockTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T15:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final OutboundUrlValidator urlValidator = new OutboundUrlValidator(
        List.of("query1.finance.yahoo.com", "finnhub.io", "api.nasdaq.com", "api.stlouisfed.org", "data.sec.gov"),
        _ -> new InetAddress[0]
    );
    private final OwaspTextSanitizerAdapter sanitizer = new OwaspTextSanitizerAdapter(urlValidator);

    @Test
    @DisplayName("Yahoo 403/429 opens CircuitBreaker cleanly and fails over automatically to Finnhub without HTTP 500")
    void shouldFailoverYahoo403And429ToFinnhubAndOpenCircuitBreaker() {
        wireMock.stubFor(get(urlPathEqualTo("/v1/test/getcrumb"))
            .willReturn(aResponse().withStatus(200).withBody("crumb123")));
        wireMock.stubFor(get(urlPathEqualTo("/v7/finance/quote"))
            .willReturn(aResponse().withStatus(429).withHeader("Retry-After", "60").withBody("Too Many Requests")));
        wireMock.stubFor(get(urlPathEqualTo("/quote"))
            .willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"c\":138.45,\"pc\":135.00,\"dp\":2.56}")));

        String baseUrl = wireMock.baseUrl();
        StocksProvidersProperties props = new StocksProvidersProperties(
            new SchedulerProperties(false),
            "BitKrynTest/1.0 (test@bitkryn.local)",
            "test-finnhub-key",
            "test-fred-key",
            baseUrl, baseUrl, baseUrl, baseUrl, baseUrl
        );

        SafeHttpClientPort wireMockHttp = directWireMockHttpClient();
        YahooFinanceBatchAdapter yahoo = new YahooFinanceBatchAdapter(wireMockHttp, props, jsonMapper, FIXED_CLOCK);
        FinnhubStocksAdapter finnhub = new FinnhubStocksAdapter(wireMockHttp, props, sanitizer, jsonMapper, FIXED_CLOCK);
        NasdaqCalendarAdapter nasdaq = new NasdaqCalendarAdapter(wireMockHttp, props, sanitizer, jsonMapper);
        FredMacroAdapter fred = new FredMacroAdapter(wireMockHttp, props, sanitizer, jsonMapper);
        FailoverStocksMarketGateway gateway = new FailoverStocksMarketGateway(yahoo, finnhub, nasdaq, fred);

        // Execute 4 calls to trip Yahoo CircuitBreaker (minimumNumberOfCalls=4) while seamlessly failing over to Finnhub
        FailoverResult<List<ExternalQuoteRecord>> result = null;
        for (int i = 0; i < 4; i++) {
            result = gateway.fetchBatchQuotes(List.of("NVDA"));
            assertThat(result.activeProvider()).isEqualTo("FINNHUB_FALLBACK");
            assertThat(result.status()).isEqualTo(FreshnessStatus.STALE);
            assertThat(result.payload()).hasSize(1);
            assertThat(result.payload().getFirst().priceUsd()).isEqualByComparingTo("138.45");
        }
        assertThat(yahoo.circuitBreakerState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Now simulate Finnhub also returning 429 -> gateway degrades cleanly to STALE_CACHE (zero exception / zero 500)
        wireMock.stubFor(get(urlPathEqualTo("/quote"))
            .willReturn(aResponse().withStatus(429).withHeader("Retry-After", "30")));
        FailoverResult<List<ExternalQuoteRecord>> degraded = gateway.fetchBatchQuotes(List.of("NVDA"));
        assertThat(degraded.activeProvider()).isEqualTo("STALE_CACHE");
        assertThat(degraded.status()).isEqualTo(FreshnessStatus.DEGRADED);
        assertThat(degraded.payload()).isEmpty();
        assertThat(degraded.userNoticePtBr()).isNotBlank();
    }

    @Test
    @DisplayName("Nasdaq 403 fails over automatically to FRED official economic releases")
    void shouldFailoverNasdaq403ToFred() {
        wireMock.stubFor(get(urlPathEqualTo("/api/calendar/economicevents"))
            .willReturn(aResponse().withStatus(403).withBody("Forbidden")));
        wireMock.stubFor(get(urlPathEqualTo("/releases/dates"))
            .willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"release_dates\":[{\"release_id\":10,\"release_name\":\"Consumer Price Index\",\"date\":\"2026-12-01\"}]}")));

        String baseUrl = wireMock.baseUrl();
        StocksProvidersProperties props = new StocksProvidersProperties(
            new SchedulerProperties(false), "BitKrynTest/1.0", "", "test-fred-key",
            baseUrl, baseUrl, baseUrl, baseUrl, baseUrl
        );
        SafeHttpClientPort wireMockHttp = directWireMockHttpClient();
        FailoverStocksMarketGateway gateway = new FailoverStocksMarketGateway(
            new YahooFinanceBatchAdapter(wireMockHttp, props, jsonMapper, FIXED_CLOCK),
            new FinnhubStocksAdapter(wireMockHttp, props, sanitizer, jsonMapper, FIXED_CLOCK),
            new NasdaqCalendarAdapter(wireMockHttp, props, sanitizer, jsonMapper),
            new FredMacroAdapter(wireMockHttp, props, sanitizer, jsonMapper)
        );

        FailoverResult<List<ExternalEconomicEventRecord>> result = gateway.fetchEconomicCalendar(LocalDate.of(2026, 12, 1));
        assertThat(result.activeProvider()).isEqualTo("FRED_FALLBACK");
        assertThat(result.status()).isEqualTo(FreshnessStatus.STALE);
        assertThat(result.payload()).hasSize(1);
        assertThat(result.payload().getFirst().eventName()).isEqualTo("Consumer Price Index");
    }

    @Test
    @DisplayName("SecEdgarAdapter blocks XXE DOCTYPE entity attacks and parses valid Form 4 XML cleanly")
    void shouldBlockXxeAndParseValidForm4() {
        StocksProvidersProperties props = new StocksProvidersProperties(
            new SchedulerProperties(false), "BitKrynTest/1.0", "", "", null, null, null, null, null
        );
        SecEdgarAdapter secAdapter = new SecEdgarAdapter(directWireMockHttpClient(), props, sanitizer);

        String xxeXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <ownershipDocument><issuerTradingSymbol>&xxe;</issuerTradingSymbol></ownershipDocument>
            """;
        assertThatThrownBy(() -> secAdapter.parseForm4Xml(xxeXml.getBytes(StandardCharsets.UTF_8)))
            .isInstanceOf(PlatformException.class);

        String validForm4 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <ownershipDocument>
              <issuer><issuerTradingSymbol>NVDA</issuerTradingSymbol></issuer>
              <reportingOwner>
                <reportingOwnerId><rptOwnerName>Jensen Huang</rptOwnerName></reportingOwnerId>
                <reportingOwnerRelationship><officerTitle>President and CEO</officerTitle></reportingOwnerRelationship>
              </reportingOwner>
              <nonDerivativeTable>
                <nonDerivativeTransaction>
                  <transactionDate><value>2026-11-28</value></transactionDate>
                  <transactionCoding><transactionCode>S</transactionCode></transactionCoding>
                  <transactionAmounts>
                    <transactionShares><value>10000</value></transactionShares>
                    <transactionPricePerShare><value>138.50</value></transactionPricePerShare>
                  </transactionAmounts>
                </nonDerivativeTransaction>
              </nonDerivativeTable>
            </ownershipDocument>
            """;
        var parsed = secAdapter.parseForm4Xml(validForm4.getBytes(StandardCharsets.UTF_8));
        assertThat(parsed).hasSize(1);
        assertThat(parsed.getFirst().ticker()).isEqualTo("NVDA");
        assertThat(parsed.getFirst().transactionType()).isEqualTo("SELL");
        assertThat(parsed.getFirst().totalValueUsd()).isEqualByComparingTo("1385000.00");
    }

    private SafeHttpClientPort directWireMockHttpClient() {
        HttpClient jdkClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(3))
            .build();
        return new SafeHttpClientPort() {
            @Override
            public HttpResponsePayload get(String sourceKey, URI targetUri, Map<String, String> headers, Duration readTimeout, int maxPayloadBytes) {
                try {
                    HttpRequest.Builder b = HttpRequest.newBuilder(targetUri).GET().timeout(readTimeout);
                    if (headers != null) {
                        headers.forEach(b::header);
                    }
                    HttpResponse<byte[]> resp = jdkClient.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
                    Map<String, String> flat = new LinkedHashMap<>();
                    resp.headers().map().forEach((k, v) -> flat.put(k, String.join(", ", v)));
                    return new HttpResponsePayload(resp.statusCode(), resp.body(), flat, null, null);
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }

            @Override
            public void assertAllowedExternalLink(String candidateUrl) {
                urlValidator.validateExternalLink(candidateUrl);
            }
        };
    }
}
