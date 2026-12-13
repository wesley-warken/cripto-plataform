package com.cryptostocks.stocks.adapter.in.web;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.stocks.application.port.in.StocksEventsUseCase;
import com.cryptostocks.stocks.application.port.in.StocksInstitutionalUseCase;
import com.cryptostocks.stocks.application.port.in.StocksIntelligenceUseCase;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase.MarketPageResult;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase.MarketSortField;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase.HighlightsBundle;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase.OverviewResult;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase.OverviewSummaryBlocks;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase.RsiExtremesView;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase.UsEventsAndIposView;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase.FiveYearOverviewView;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase.InstrumentSummaryView;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase.QualitativeContextView;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase.TickerDetailMetricsView;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase.TickerDetailResult;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.domain.model.ComparisonSet;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
    StocksOverviewController.class,
    StocksMarketController.class,
    StocksEventsController.class,
    StocksInstitutionalController.class,
    StocksReportsController.class
})
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class,
    StocksProblemExceptionHandler.class,
    OnDemandLookupRateLimiter.class
})
@TestPropertySource(properties = {
    "app.security.cors.allowed-origins=http://localhost:5173",
    "app.security.rate-limit.enabled=true",
    "app.security.rate-limit.ai-per-minute=3",
    "app.security.rate-limit.ai-per-hour=15"
})
class StocksControllerContractTest {

    private static final Instant AS_OF = Instant.parse("2026-12-01T15:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter globalRateLimitFilter;

    @Autowired
    private OnDemandLookupRateLimiter onDemandRateLimiter;

    @MockitoBean
    private StocksOverviewUseCase overviewUseCase;

    @MockitoBean
    private StocksMarketUseCase marketUseCase;

    @MockitoBean
    private StocksTickerUseCase tickerUseCase;

    @MockitoBean
    private StocksEventsUseCase eventsUseCase;

    @MockitoBean
    private StocksInstitutionalUseCase institutionalUseCase;

    @MockitoBean
    private StocksIntelligenceUseCase intelligenceUseCase;

    @BeforeEach
    void resetLimiters() {
        globalRateLimitFilter.resetBuckets();
        onDemandRateLimiter.resetBuckets();
    }

    @Test
    @DisplayName("GET /api/v1/stocks/overview returns canonical OpenAPI 3.1 payload with OWASP security headers")
    void shouldReturnOverviewWithSecurityHeaders() throws Exception {
        FreshnessView fresh = new FreshnessView("OVERVIEW", CadenceTier.INTRADAY_15M, FreshnessStatus.FRESH, false, AS_OF, "YAHOO_BATCH", StocksConstants.DISPLAY_TIMEZONE, null);
        when(overviewUseCase.getOverview(any())).thenReturn(new OverviewResult(
            StocksConstants.MARKET_FOCUS_LABEL_PT,
            List.of(),
            new HighlightsBundle(List.of(), List.of(), List.of()),
            List.of(),
            new OverviewSummaryBlocks(List.of(), List.of(), List.of(), new RsiExtremesView(List.of(), List.of()), List.of(), new UsEventsAndIposView(List.of(), List.of()), List.of()),
            fresh,
            Map.of("NEWS", fresh)
        ));

        mockMvc.perform(get("/api/v1/stocks/overview").param("sectorPeriod", "DAY"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(jsonPath("$.marketFocusLabelPt").value(StocksConstants.MARKET_FOCUS_LABEL_PT))
            .andExpect(jsonPath("$.freshness.status").value("FRESH"))
            .andExpect(jsonPath("$.freshness.stale").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/stocks/market rejects SQLi sort attempt with RFC 9457 HTTP 422 INVALID_SORT_FIELD")
    void shouldRejectSqlInjectionSortWithRfc9457() throws Exception {
        when(marketUseCase.queryMarket(any())).thenAnswer(inv -> {
            StocksMarketUseCase.MarketScreenerQuery q = inv.getArgument(0);
            MarketSortField.parse(q.sort());
            return new MarketPageResult(List.of(), 0, 50, 0, 0, new FreshnessView("MARKET", CadenceTier.INTRADAY_15M, FreshnessStatus.FRESH, false, AS_OF, "YAHOO_BATCH", StocksConstants.DISPLAY_TIMEZONE, null));
        });

        mockMvc.perform(get("/api/v1/stocks/market").param("sort", "price_usd;DROP TABLE st_stock_instrument,asc"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("INVALID_SORT_FIELD"))
            .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    @DisplayName("GET /api/v1/stocks/compare enforces 1..3 distinct tickers returning HTTP 422 on 4th or duplicate")
    void shouldRejectCompareExcessAndDuplicates() throws Exception {
        when(tickerUseCase.compareStocks(any(), any())).thenAnswer(inv -> {
            List<String> tickers = inv.getArgument(0);
            ComparisonSet.of(tickers);
            return null;
        });

        mockMvc.perform(get("/api/v1/stocks/compare").param("tickers", "AAPL,MSFT,GOOGL,NVDA"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("COMPARE_LIMIT_EXCEEDED"));

        mockMvc.perform(get("/api/v1/stocks/compare").param("tickers", "AAPL,AAPL"))
            .andExpect(status().is(422))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("DUPLICATE_TICKER_IN_COMPARE"));
    }

    @Test
    @DisplayName("GET /api/v1/stocks/tickers/{ticker} enforces Bucket4j 3 req/min on cold lookups returning 429 + Retry-After")
    void shouldEnforceBucket4jOnColdTickerLookup() throws Exception {
        FreshnessView fresh = new FreshnessView("TICKER_DETAIL", CadenceTier.INTRADAY_15M, FreshnessStatus.FRESH, false, AS_OF, "YAHOO_BATCH", StocksConstants.DISPLAY_TIMEZONE, null);
        MarketStockRowView row = new MarketStockRowView(
            "PLTR", "Palantir Technologies", SectorCode.INFORMATION_TECHNOLOGY, "Tecnologia da Informação",
            new BigDecimal("65.40"), new BigDecimal("2.15"), new BigDecimal("140000000000"), new BigDecimal("190.00"),
            null, null, new BigDecimal("210.00"), new BigDecimal("64.50"), new BigDecimal("-4.20"), null, MarketSessionState.CLOSED
        );
        TickerDetailResult detail = new TickerDetailResult(
            new InstrumentSummaryView("PLTR", "Palantir Technologies", "NASDAQ", SectorCode.INFORMATION_TECHNOLOGY, "Tecnologia da Informação", "Software", null, false),
            new TickerDetailMetricsView(row, new BigDecimal("68.20"), new BigDecimal("16.00"), null, null, null, AS_OF, null, null),
            List.of(),
            new QualitativeContextView(List.of("Ponto favorável"), List.of("Ponto de atenção"), List.of("Ponto de risco"), GenerationSource.DETERMINISTIC_FALLBACK, AS_OF, StocksConstants.NON_ADVISORY_DISCLAIMER_PT),
            List.of(), null, List.of(), List.of(),
            new FiveYearOverviewView(false, 1200, null, "Histórico < 5 anos", null, null, null, List.of()),
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT, fresh, Map.of()
        );
        when(tickerUseCase.isTickerCachedLocally(anyString())).thenReturn(false);
        when(tickerUseCase.getTickerDetail(anyString(), any())).thenReturn(detail);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/v1/stocks/tickers/PLTR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instrument.ticker").value("PLTR"))
                .andExpect(jsonPath("$.metrics.priceUsd").value("65.4"))
                .andExpect(jsonPath("$.metrics.marketStatus").value("CLOSED"));
        }

        // 4th cold lookup within 1 min MUST return 429 + Retry-After + RFC 9457
        mockMvc.perform(get("/api/v1/stocks/tickers/PLTR"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("GET /api/v1/stocks/status returns isolated subview freshness list")
    void shouldReturnSubviewsStatus() throws Exception {
        FreshnessView f1 = new FreshnessView("OVERVIEW", CadenceTier.INTRADAY_15M, FreshnessStatus.FRESH, false, AS_OF, "YAHOO_BATCH", StocksConstants.DISPLAY_TIMEZONE, null);
        FreshnessView f2 = new FreshnessView("ECONOMIC_CALENDAR", CadenceTier.DAILY, FreshnessStatus.STALE, true, AS_OF, "FRED_FALLBACK", StocksConstants.DISPLAY_TIMEZONE, "Contingência FRED");
        when(intelligenceUseCase.getSubviewsStatus()).thenReturn(new StocksIntelligenceUseCase.SubviewsStatusResult(AS_OF, List.of(f1, f2)));

        mockMvc.perform(get("/api/v1/stocks/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subviews", hasSize(2)))
            .andExpect(jsonPath("$.subviews[1].stale").value(true))
            .andExpect(jsonPath("$.subviews[1].activeProvider").value("FRED_FALLBACK"));
    }

    @Test
    @DisplayName("GET /api/v1/stocks/funds exposes mandatory global 13F lag disclosure notice")
    void shouldReturnFundsWithLagDisclosure() throws Exception {
        FreshnessView fresh = new FreshnessView("FUNDS", CadenceTier.QUARTERLY_13F, FreshnessStatus.FRESH, false, AS_OF, "SEC_EDGAR", StocksConstants.DISPLAY_TIMEZONE, null);
        when(institutionalUseCase.listFunds(any(), anyInt(), anyInt())).thenReturn(
            new StocksInstitutionalUseCase.FundsPageResult(StocksConstants.FORM_13F_LAG_DISCLOSURE_PT, List.of(), 0, 50, 0, 0, fresh)
        );

        mockMvc.perform(get("/api/v1/stocks/funds"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.global13fLagDisclosurePtBr").value(StocksConstants.FORM_13F_LAG_DISCLOSURE_PT));
    }
}
