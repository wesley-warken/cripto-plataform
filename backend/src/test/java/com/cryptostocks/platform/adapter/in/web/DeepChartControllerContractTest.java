package com.cryptostocks.platform.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase.DeepChartHistoryPage;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase.SanitizedImageContent;
import com.cryptostocks.platform.domain.deepchart.ChartReading;
import com.cryptostocks.platform.domain.deepchart.ChartReading.ConfidenceLabel;
import com.cryptostocks.platform.domain.deepchart.ChartReading.ObservedPattern;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PredominantTrend;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PriceRegion;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import com.cryptostocks.platform.domain.deepchart.DeepChartStatus;
import com.cryptostocks.platform.domain.deepchart.NonAdvisoryPolicyGuard;
import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = DeepChartController.class)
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
    "app.security.rate-limit.ai-per-minute=3",
    "app.security.rate-limit.ai-per-hour=15"
})
class DeepChartControllerContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @MockitoBean
    private AnalyzeDeepChartUseCase analyzeUseCase;

    @MockitoBean
    private ManageDeepChartHistoryUseCase historyUseCase;

    @BeforeEach
    void resetRateLimits() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("POST /api/v1/deep-chart/analyses returns 201 COMPLETED with DecimalString regions and disclaimer")
    void shouldReturn201ForCompleteChartAnalysis() throws Exception {
        UUID id = UUID.randomUUID();
        DeepChartAnalysis completed = sampleCompletedAnalysis(id);
        when(analyzeUseCase.analyze(any())).thenReturn(completed);

        MockMultipartFile file = new MockMultipartFile(
            "file", "btc-1d-valid.png", "image/png", loadFixture("fixtures/btc-1d-valid.png")
        );

        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(file).param("marketHint", "CRYPTO"))
            .andExpect(status().isCreated())
            .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/deep-chart/analyses/" + id))
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.previewImageUrl").value("/api/v1/deep-chart/analyses/" + id + "/image"))
            .andExpect(jsonPath("$.sanitizedMimeType").value("image/png"))
            .andExpect(jsonPath("$.priceScaleDetected").value(true))
            .andExpect(jsonPath("$.predominantTrend").value("BULLISH"))
            .andExpect(jsonPath("$.supportRegions[0].priceLow").value("88000.00"))
            .andExpect(jsonPath("$.supportRegions[0].priceHigh").value("89500.00"))
            .andExpect(jsonPath("$.resistanceRegions[0].priceLow").value("96000.00"))
            .andExpect(jsonPath("$.resistanceRegions[0].priceHigh").value("98500.00"))
            .andExpect(jsonPath("$.retryable").value(false))
            .andExpect(jsonPath("$.nonAdvisoryDisclaimer").value(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR));
    }

    @Test
    @DisplayName("POST /api/v1/deep-chart/analyses returns 201 COMPLETED_PARTIAL_NO_SCALE when price axis is missing")
    void shouldReturn201ForPartialNoPriceScale() throws Exception {
        UUID id = UUID.randomUUID();
        DeepChartAnalysis partial = new DeepChartAnalysis(
            id,
            OwnerId.DEFAULT_INSTANCE_OWNER,
            DeepChartStatus.COMPLETED_PARTIAL_NO_SCALE,
            UUID.randomUUID(),
            "image/png",
            "image/png",
            12713L,
            640,
            400,
            DeepChartMarketHint.CRYPTO,
            new ChartReading(
                "ETH",
                "4H",
                false,
                PredominantTrend.SIDEWAYS,
                List.of(new ObservedPattern("Consolidação Lateral", "Oscilação sem rompimento", ConfidenceLabel.MEDIA)),
                List.of(),
                List.of(),
                "Estrutura de consolidação observada sem eixo numérico.",
                "Eixo numérico de preços não identificado com clareza na imagem; leitura parcial apresentada sem níveis exatos de preço."
            ),
            null,
            null,
            NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR,
            "GEMINI_FREE",
            "gemini-2.5-flash",
            850,
            Instant.parse("2026-11-26T23:30:00Z"),
            Instant.parse("2026-11-26T23:30:01Z")
        );
        when(analyzeUseCase.analyze(any())).thenReturn(partial);

        MockMultipartFile file = new MockMultipartFile(
            "file", "eth-no-price-axis.png", "image/png", loadFixture("fixtures/eth-no-price-axis.png")
        );

        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(file))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("COMPLETED_PARTIAL_NO_SCALE"))
            .andExpect(jsonPath("$.priceScaleDetected").value(false))
            .andExpect(jsonPath("$.supportRegions", hasSize(0)))
            .andExpect(jsonPath("$.resistanceRegions", hasSize(0)))
            .andExpect(jsonPath("$.partialScaleNotice").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/v1/deep-chart/analyses maps 413, 415, 422, and 503 with RFC 9457 ProblemDetail")
    void shouldReturn413_415_422_And_503WithExtensions() throws Exception {
        // 413 Payload Too Large (> 10 MB)
        MockMultipartFile hugeFile = new MockMultipartFile(
            "file", "huge.png", "image/png", new byte[10_485_761]
        );
        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(hugeFile))
            .andExpect(status().isContentTooLarge())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));

        // 415 Unsupported Media Type (SVG/polyglot)
        doThrow(new PlatformException(
            ErrorCode.UNSUPPORTED_MEDIA_TYPE,
            415,
            "Formato de Imagem Não Suportado",
            "SVG e poliglotas bloqueados."
        )).when(analyzeUseCase).analyze(any());
        MockMultipartFile fakeSvg = new MockMultipartFile(
            "file", "fake-svg-as-png.png", "image/png", loadFixture("fixtures/fake-svg-as-png.png")
        );
        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(fakeSvg))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        // 422 Invalid Image / Not a Chart / >16MP
        doThrow(new PlatformException(
            ErrorCode.INVALID_IMAGE_CONTENT,
            422,
            "Imagem Inadequada para Leitura Gráfica",
            "Não corresponde a um gráfico legível."
        )).when(analyzeUseCase).analyze(any());
        MockMultipartFile validFile = new MockMultipartFile(
            "file", "btc-1d-valid.png", "image/png", loadFixture("fixtures/btc-1d-valid.png")
        );
        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(validFile))
            .andExpect(status().isUnprocessableContent())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("INVALID_IMAGE_CONTENT"));

        // Reset bucket before 503 test (3 AI requests already consumed above)
        rateLimitFilter.resetBuckets();

        // 503 AI_QUOTA_EXCEEDED with Retry-After + analysisId/retryable/retryAfterSeconds extensions
        UUID failedId = UUID.randomUUID();
        doThrow(new PlatformException(
            ErrorCode.AI_QUOTA_EXCEEDED,
            503,
            "Limite Temporário da IA Gratuita Atingido",
            "Cota gratuita atingida; pré-visualização preservada.",
            Map.of("analysisId", failedId.toString(), "retryable", true, "retryAfterSeconds", 60)
        )).when(analyzeUseCase).analyze(any());
        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(validFile))
            .andExpect(status().isServiceUnavailable())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"))
            .andExpect(jsonPath("$.code").value("AI_QUOTA_EXCEEDED"))
            .andExpect(jsonPath("$.analysisId").value(failedId.toString()))
            .andExpect(jsonPath("$.retryable").value(true))
            .andExpect(jsonPath("$.retryAfterSeconds").value(60));
    }

    @Test
    @DisplayName("Bucket4j enforces 3 req/min on POST /api/v1/deep-chart/analyses returning 429 RFC 9457")
    void shouldEnforceBucket4jRateLimitOn4thRequest() throws Exception {
        when(analyzeUseCase.analyze(any())).thenReturn(sampleCompletedAnalysis(UUID.randomUUID()));
        MockMultipartFile file = new MockMultipartFile(
            "file", "btc-1d-valid.png", "image/png", loadFixture("fixtures/btc-1d-valid.png")
        );

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(file))
                .andExpect(status().isCreated());
        }

        mockMvc.perform(multipart("/api/v1/deep-chart/analyses").file(file))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
    }

    @Test
    @DisplayName("POST /api/v1/deep-chart/analyses/{id}/retry handles 200, 409 conflict, and 503 quota")
    void shouldHandleRetryEndpointStatuses() throws Exception {
        UUID id = UUID.randomUUID();
        when(analyzeUseCase.retry(id)).thenReturn(sampleCompletedAnalysis(id));

        mockMvc.perform(post("/api/v1/deep-chart/analyses/{id}/retry", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        doThrow(new PlatformException(
            ErrorCode.BUSINESS_RULE_VIOLATION,
            409,
            "Análise Não Elegível para Nova Tentativa",
            "Análise já concluída."
        )).when(analyzeUseCase).retry(id);
        mockMvc.perform(post("/api/v1/deep-chart/analyses/{id}/retry", id))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        doThrow(new PlatformException(
            ErrorCode.AI_QUOTA_EXCEEDED,
            503,
            "Limite Temporário da IA Gratuita Atingido",
            "Ainda sem cota.",
            Map.of("analysisId", id.toString(), "retryable", true, "retryAfterSeconds", 45)
        )).when(analyzeUseCase).retry(id);
        mockMvc.perform(post("/api/v1/deep-chart/analyses/{id}/retry", id))
            .andExpect(status().isServiceUnavailable())
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "45"))
            .andExpect(jsonPath("$.analysisId").value(id.toString()))
            .andExpect(jsonPath("$.retryable").value(true));
    }

    @Test
    @DisplayName("GET history, GET by id, GET /image (nosniff + inline + no EXIF), and DELETE (204 then 404)")
    void shouldServeHistoryDetailSanitizedImageAndDelete() throws Exception {
        UUID id = UUID.randomUUID();
        DeepChartAnalysis analysis = sampleCompletedAnalysis(id);

        when(historyUseCase.listHistory(0, 25))
            .thenReturn(new DeepChartHistoryPage(List.of(analysis), 0, 25, 1L, 1));
        mockMvc.perform(get("/api/v1/deep-chart/analyses"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.acceptedFormats", hasSize(3)))
            .andExpect(jsonPath("$.maxFileSizeBytes").value(10_485_760));

        when(historyUseCase.getById(id)).thenReturn(analysis);
        mockMvc.perform(get("/api/v1/deep-chart/analyses/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id.toString()))
            .andExpect(jsonPath("$.detectedSymbol").value("BTC/USD"));

        byte[] cleanPng = loadFixture("fixtures/btc-1d-valid.png");
        when(historyUseCase.loadSanitizedImage(id))
            .thenReturn(new SanitizedImageContent(cleanPng, "image/png"));
        MvcResult imageResult = mockMvc.perform(get("/api/v1/deep-chart/analyses/{id}/image", id))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline"))
            .andReturn();
        String imageBody = new String(imageResult.getResponse().getContentAsByteArray(), StandardCharsets.ISO_8859_1);
        assertThat(imageBody).doesNotContain("Exif");

        doNothing().when(historyUseCase).delete(id);
        mockMvc.perform(delete("/api/v1/deep-chart/analyses/{id}", id))
            .andExpect(status().isNoContent());

        doThrow(new PlatformException(
            ErrorCode.RESOURCE_NOT_FOUND, 404, "Análise Deep Chart Não Encontrada", "Não encontrada."
        )).when(historyUseCase).getById(id);
        mockMvc.perform(get("/api/v1/deep-chart/analyses/{id}", id))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    private DeepChartAnalysis sampleCompletedAnalysis(UUID id) {
        return new DeepChartAnalysis(
            id,
            OwnerId.DEFAULT_INSTANCE_OWNER,
            DeepChartStatus.COMPLETED,
            UUID.randomUUID(),
            "image/png",
            "image/png",
            15259L,
            640,
            400,
            DeepChartMarketHint.CRYPTO,
            new ChartReading(
                "BTC/USD",
                "1D",
                true,
                PredominantTrend.BULLISH,
                List.of(new ObservedPattern("Canal de Alta", "Topos e fundos ascendentes", ConfidenceLabel.ALTA)),
                List.of(new PriceRegion(new BigDecimal("88000.00"), new BigDecimal("89500.00"), "Suporte recente")),
                List.of(new PriceRegion(new BigDecimal("96000.00"), new BigDecimal("98500.00"), "Resistência superior")),
                "Tendência predominante de alta observada em gráfico diário.",
                null
            ),
            null,
            null,
            NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR,
            "GEMINI_FREE",
            "gemini-2.5-flash",
            1120,
            Instant.parse("2026-11-26T23:30:00Z"),
            Instant.parse("2026-11-26T23:30:01Z")
        );
    }

    private byte[] loadFixture(String resourcePath) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            assertThat(in).as("Fixture %s must exist", resourcePath).isNotNull();
            return in.readAllBytes();
        }
    }
}
