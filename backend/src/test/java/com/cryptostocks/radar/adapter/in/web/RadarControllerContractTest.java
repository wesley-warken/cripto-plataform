package com.cryptostocks.radar.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.BollingerPoint;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.CandlePoint;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.InlineChartResult;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.RsiPoint;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase.MacroHeaderResult;
import com.cryptostocks.radar.application.port.in.ManageRadarFavoritesUseCase;
import com.cryptostocks.radar.application.port.in.ManageRadarFavoritesUseCase.FavoriteMutationResult;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarMetadataSummary;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarQueryCommand;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarQueryResult;
import com.cryptostocks.radar.application.service.RadarConstants;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.radar.domain.enums.EmptyReason;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
    RadarMacroController.class,
    RadarMetadataController.class,
    RadarScreeningController.class,
    RadarInlineChartController.class,
    RadarFavoritesController.class
})
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class
})
@TestPropertySource(properties = {
    "app.security.cors.allowed-origins=http://localhost:5173",
    "app.security.rate-limit.enabled=true",
    "app.security.rate-limit.read-per-minute=120",
    "app.security.rate-limit.read-burst=40",
    "app.security.rate-limit.write-per-minute=30",
    "app.security.rate-limit.write-burst=3"
})
class RadarControllerContractTest {

    private static final Instant AS_OF = Instant.parse("2026-11-26T18:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @MockitoBean
    private GetMacroHeaderUseCase macroHeaderUseCase;

    @MockitoBean
    private QueryRadarViewUseCase queryRadarViewUseCase;

    @MockitoBean
    private GetInlineChartUseCase inlineChartUseCase;

    @MockitoBean
    private ManageRadarFavoritesUseCase favoritesUseCase;

    @BeforeEach
    void resetBuckets() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("GET /api/v1/radar/macro returns 4 canonical macro cards with isolated STALE status and OWASP headers")
    void shouldReturnMacroHeaderWithIsolatedDegradation() throws Exception {
        List<MacroIndicator> indicators = List.of(
            new MacroIndicator(MacroIndicatorKey.BTC_DAILY_SENTIMENT, "Sentimento Diário do Bitcoin",
                new BigDecimal("64.0000"), "INDEX_0_100", "GANANCIA", null,
                RadarFreshnessStatus.FRESH, "ALTERNATIVE_ME", AS_OF, AS_OF, null),
            new MacroIndicator(MacroIndicatorKey.BTC_DOMINANCE, "Dominância do Bitcoin (%)",
                new BigDecimal("57.4200"), "PERCENT", null, new BigDecimal("0.3500"),
                RadarFreshnessStatus.FRESH, "COINGECKO", AS_OF, AS_OF, null),
            new MacroIndicator(MacroIndicatorKey.USD_TREND, "Tendência do Dólar (USD)",
                new BigDecimal("104.2500"), "INDEX_POINTS", "ALTA", new BigDecimal("0.1200"),
                RadarFreshnessStatus.FRESH, "YAHOO_FINANCE", AS_OF, AS_OF, null),
            new MacroIndicator(MacroIndicatorKey.GOLD_TREND, "Tendência do Ouro",
                new BigDecimal("2640.5000"), "USD_OZ", "ALTA", null,
                RadarFreshnessStatus.STALE, "YAHOO_FINANCE", AS_OF.minusSeconds(1800), AS_OF, "UPSTREAM_UNAVAILABLE")
        );

        when(macroHeaderUseCase.getMacroHeader()).thenReturn(
            new MacroHeaderResult(indicators, 15, AS_OF, RadarConstants.NON_ADVISORY_NOTICE)
        );

        mockMvc.perform(get("/api/v1/radar/macro"))
            .andExpect(status().isOk())
            .andExpect(header().exists("Content-Security-Policy"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(jsonPath("$.refreshCadenceMinutes").value(15))
            .andExpect(jsonPath("$.indicators.length()").value(4))
            .andExpect(jsonPath("$.indicators[0].key").value("BTC_DAILY_SENTIMENT"))
            .andExpect(jsonPath("$.indicators[0].numericValue").value("64.0000"))
            .andExpect(jsonPath("$.indicators[3].key").value("GOLD_TREND"))
            .andExpect(jsonPath("$.indicators[3].status").value("STALE"))
            .andExpect(jsonPath("$.indicators[3].stale").value(true))
            .andExpect(jsonPath("$.nonAdvisoryNotice").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/v1/radar/metadata returns all 11 canonical views with filterable column whitelists")
    void shouldReturnMetadataForAll11Views() throws Exception {
        when(queryRadarViewUseCase.getMetadata()).thenReturn(
            new RadarMetadataSummary(250, 5, 15, AS_OF, RadarFreshnessStatus.FRESH, RadarConstants.NON_ADVISORY_NOTICE)
        );

        mockMvc.perform(get("/api/v1/radar/metadata"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.universeSize").value(250))
            .andExpect(jsonPath("$.indicatorCadenceMinutes").value(5))
            .andExpect(jsonPath("$.macroCadenceMinutes").value(15))
            .andExpect(jsonPath("$.views.length()").value(11))
            .andExpect(jsonPath("$.views[0].viewKey").value("btc-alt"))
            .andExpect(jsonPath("$.views[0].endpoint").value("/api/v1/radar/btc-alt/query"));
    }

    @Test
    @DisplayName("POST /api/v1/radar/macd/query preserves stablecoins (USDT isStablecoin=true) and DecimalString values")
    void shouldPreserveStablecoinsInMacdQuery() throws Exception {
        AssetTechnicalSnapshot usdt = sampleSnapshot("USDT", "Tether", true, 3, new BigDecimal("1.00040000"));
        when(queryRadarViewUseCase.queryView(any(RadarQueryCommand.class))).thenReturn(
            sampleResult(List.of(usdt), Set.of("USDT"), false, null, MovingAverageType.EMA)
        );

        mockMvc.perform(post("/api/v1/radar/macd/query")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sort\":\"rank,asc\",\"page\":0,\"size\":50}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currency").value("USD"))
            .andExpect(jsonPath("$.items[0].symbol").value("USDT"))
            .andExpect(jsonPath("$.items[0].isStablecoin").value(true))
            .andExpect(jsonPath("$.items[0].isFavorite").value(true))
            .andExpect(jsonPath("$.items[0].currentPrice").value("1.00040000"))
            .andExpect(jsonPath("$.items[0].macdStatus").value("POSITIVO"))
            .andExpect(jsonPath("$.nonAdvisoryNotice").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/v1/radar/support-resistance/query returns CLASSIC_DAILY_PIVOT_POINTS and adaptive precision")
    void shouldReturnClassicPivotPoints() throws Exception {
        AssetTechnicalSnapshot btc = sampleSnapshot("BTC", "Bitcoin", false, 1, new BigDecimal("68000.00000000"));
        when(queryRadarViewUseCase.queryView(any(RadarQueryCommand.class))).thenReturn(
            sampleResult(List.of(btc), Set.of(), false, null, MovingAverageType.EMA)
        );

        mockMvc.perform(post("/api/v1/radar/support-resistance/query")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.method").value("CLASSIC_DAILY_PIVOT_POINTS"))
            .andExpect(jsonPath("$.items[0].symbol").value("BTC"))
            .andExpect(jsonPath("$.items[0].pivotPoint").value("68000.00000000"))
            .andExpect(jsonPath("$.items[0].support1").value("66000.00000000"))
            .andExpect(jsonPath("$.items[0].resistance1").value("70000.00000000"));
    }

    @Test
    @DisplayName("POST /api/v1/radar/btc-alt/query returns 200 OK with contradictoryFiltersDetected=true and rejects SQLi with 422")
    void shouldHandleContradictoryFiltersAndRejectSqliWith422() throws Exception {
        when(queryRadarViewUseCase.queryView(any(RadarQueryCommand.class))).thenReturn(
            sampleResult(List.of(), Set.of(), true, EmptyReason.NO_MATCHING_ASSETS, MovingAverageType.EMA)
        );

        mockMvc.perform(post("/api/v1/radar/btc-alt/query")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"conditions\":[{\"field\":\"btcRel1d\",\"operator\":\"GTE\",\"value\":\"10\"},{\"field\":\"btcRel1d\",\"operator\":\"LT\",\"value\":\"0\"}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty())
            .andExpect(jsonPath("$.contradictoryFiltersDetected").value(true))
            .andExpect(jsonPath("$.emptyReason").value("NO_MATCHING_ASSETS"));

        when(queryRadarViewUseCase.queryView(any(RadarQueryCommand.class))).thenThrow(
            new PlatformException(ErrorCode.VALIDATION_ERROR, 422, "Ordenação Inválida", "Campo fora da whitelist.")
        );

        mockMvc.perform(post("/api/v1/radar/rsi/query")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sort\":\"rank; DROP TABLE rd_asset_snapshot--\"}"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    @DisplayName("GET /api/v1/radar/assets/{symbol}/inline-chart returns OHLCV, RSI, and BOLLINGER overlay as DecimalString")
    void shouldReturnInlineChartWithBollingerOverlay() throws Exception {
        InlineChartResult chart = new InlineChartResult(
            "BTC", "Bitcoin", 1, RadarTimeframe.H4, CurrencyCode.USD, 2,
            List.of(new CandlePoint(AS_OF, new BigDecimal("67500.00"), new BigDecimal("68500.00"),
                new BigDecimal("67000.00"), new BigDecimal("68000.00"), new BigDecimal("120000000"))),
            List.of(new RsiPoint(AS_OF, new BigDecimal("58.2500"), new BigDecimal("54.1000"))),
            List.of(ChartOverlay.BOLLINGER),
            List.of(new BollingerPoint(AS_OF, new BigDecimal("70000.00"), new BigDecimal("68000.00"), new BigDecimal("66000.00"))),
            AS_OF, false, RadarFreshnessStatus.FRESH, RadarConstants.NON_ADVISORY_NOTICE
        );

        when(inlineChartUseCase.getInlineChart(
            eq("BTC"), eq(RadarTimeframe.H4), eq(List.of(ChartOverlay.BOLLINGER)), eq(null), eq(150)
        )).thenReturn(chart);

        mockMvc.perform(get("/api/v1/radar/assets/BTC/inline-chart")
                .param("timeframe", "4h")
                .param("overlays", "BOLLINGER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.symbol").value("BTC"))
            .andExpect(jsonPath("$.timeframe").value("4h"))
            .andExpect(jsonPath("$.currency").value("USD"))
            .andExpect(jsonPath("$.candles[0].close").value("68000.00"))
            .andExpect(jsonPath("$.rsiSeries[0].rsi").value("58.2500"))
            .andExpect(jsonPath("$.bollingerOverlay[0].upper").value("70000.00"));
    }

    @Test
    @DisplayName("Favorites endpoints delegate to unified FavoritePort and enforce Bucket4j 429 + Retry-After on write burst")
    void shouldManageFavoritesAndEnforceBucket4jRateLimit() throws Exception {
        when(favoritesUseCase.listCryptoFavorites()).thenReturn(List.of("BTC", "SOL"));
        when(favoritesUseCase.addCryptoFavorite("ETH")).thenReturn(new FavoriteMutationResult("ETH", true, 3));
        when(favoritesUseCase.removeCryptoFavorite("ETH")).thenReturn(new FavoriteMutationResult("ETH", false, 2));

        mockMvc.perform(get("/api/v1/radar/favorites"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(2))
            .andExpect(jsonPath("$.symbols[0]").value("BTC"));

        // 3 write calls succeed (write-burst=3), 4th returns 429 + Retry-After
        mockMvc.perform(put("/api/v1/radar/favorites/ETH")).andExpect(status().isOk())
            .andExpect(jsonPath("$.favorited").value(true));
        mockMvc.perform(delete("/api/v1/radar/favorites/ETH")).andExpect(status().isOk())
            .andExpect(jsonPath("$.favorited").value(false));
        mockMvc.perform(put("/api/v1/radar/favorites/ETH")).andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/radar/favorites/ETH"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    private RadarQueryResult sampleResult(
        List<AssetTechnicalSnapshot> items,
        Set<String> favs,
        boolean contradictory,
        EmptyReason emptyReason,
        MovingAverageType maType
    ) {
        return new RadarQueryResult(
            items, favs, 0, 50, items.size(), items.isEmpty() ? 0 : 1,
            AS_OF, false, RadarFreshnessStatus.FRESH, CurrencyCode.USD, BigDecimal.ONE,
            false, contradictory ? 2 : 0, contradictory, emptyReason, maType,
            RadarConstants.NON_ADVISORY_NOTICE
        );
    }

    private AssetTechnicalSnapshot sampleSnapshot(
        String symbol, String name, boolean stable, int rank, BigDecimal price
    ) {
        return new AssetTechnicalSnapshot(
            symbol, UUID.randomUUID(), name, stable, rank,
            price, new BigDecimal("100000000000.00000000"), new BigDecimal("25000000000.00000000"),
            stable ? 4 : 2, RadarFreshnessStatus.FRESH, AS_OF,
            new BigDecimal("0.0000"), new BigDecimal("1.2500"), new BigDecimal("3.4000"),
            new BigDecimal("8.1000"), new BigDecimal("15.0000"),
            new BigDecimal("0.5000"), new BigDecimal("1.2000"),
            new BigDecimal("2.1000"), new BigDecimal("5.3000"), new BigDecimal("12.0000"),
            new BigDecimal("25.0000"), new BigDecimal("40.0000"), new BigDecimal("95.0000"),
            TrendLevel.ALTA, TrendLevel.NEUTRA, "NEUTRA_TO_ALTA",
            TrendLevel.ALTA_FORTE, TrendLevel.ALTA, TrendLevel.ALTA,
            TrendLevel.ALTA, TrendLevel.ALTA, TrendLevel.NEUTRA,
            "ALTA_TO_ALTA_FORTE", "STABLE_ALTA", "NEUTRA_TO_ALTA",
            new BigDecimal("55.0000"), new BigDecimal("52.0000"),
            new BigDecimal("60.0000"), new BigDecimal("56.0000"),
            new BigDecimal("62.0000"), new BigDecimal("58.0000"),
            new BigDecimal("65.0000"), new BigDecimal("61.0000"),
            OscillatorZone.NEUTRO, OscillatorZone.NEUTRO, OscillatorZone.NEUTRO, OscillatorZone.NEUTRO,
            new BigDecimal("72.0000"), new BigDecimal("64.0000"),
            OscillatorZone.NEUTRO, OscillatorZone.NEUTRO,
            SupertrendDirection.ALTA, SupertrendDirection.ALTA, SupertrendDirection.ALTA, SupertrendDirection.ALTA,
            price.subtract(new BigDecimal("1000")), price.subtract(new BigDecimal("2000")),
            price.subtract(new BigDecimal("3000")), price.subtract(new BigDecimal("5000")),
            new BigDecimal("4.5000"), new BigDecimal("4.5000"), new BigDecimal("1.8000"),
            new BigDecimal("2.5000"), true, SignedDirection.POSITIVO,
            new BigDecimal("120.50000000"), new BigDecimal("95.20000000"), new BigDecimal("25.30000000"),
            SignedDirection.POSITIVO,
            new BigDecimal("70000.00000000"), new BigDecimal("68000.00000000"), new BigDecimal("66000.00000000"),
            RelativePosition.ABAIXO, RelativePosition.ACIMA,
            RelativePosition.ACIMA, RelativePosition.ACIMA, RelativePosition.ACIMA, RelativePosition.ACIMA,
            RelativePosition.ACIMA, RelativePosition.ACIMA, RelativePosition.ACIMA, RelativePosition.ACIMA,
            RelativePosition.ACIMA, RelativePosition.ACIMA, RelativePosition.ACIMA,
            new BigDecimal("68000.00000000"),
            new BigDecimal("66000.00000000"), new BigDecimal("64000.00000000"), new BigDecimal("62000.00000000"),
            new BigDecimal("70000.00000000"), new BigDecimal("72000.00000000"), new BigDecimal("74000.00000000")
        );
    }
}
