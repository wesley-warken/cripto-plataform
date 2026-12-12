package com.cryptostocks.shared.adapter.ai;

import com.cryptostocks.shared.port.AiAnalysisPort;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Primary AiAnalysisPort router supporting Gemini Free, Ollama Local, and gemini-then-ollama fallback.
 * Enforces Resilience4j TimeLimiter (30s) + CircuitBreaker and asserts execution OUTSIDE @Transactional.
 */
@Component
@Primary
public class RoutingAiAnalysisAdapter implements AiAnalysisPort {

    private static final Logger log = LoggerFactory.getLogger(RoutingAiAnalysisAdapter.class);

    private final GeminiAiAdapter geminiAdapter;
    private final OllamaAiAdapter ollamaAdapter;
    private final String configuredProvider;
    private final TimeLimiter timeLimiter;
    private final CircuitBreaker circuitBreaker;
    private final ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public RoutingAiAnalysisAdapter(
        GeminiAiAdapter geminiAdapter,
        OllamaAiAdapter ollamaAdapter,
        @Value("${app.ai.provider:gemini}") String configuredProvider,
        @Value("${app.ai.timeout-seconds:30}") int timeoutSeconds
    ) {
        this.geminiAdapter = geminiAdapter;
        this.ollamaAdapter = ollamaAdapter;
        this.configuredProvider = configuredProvider != null
            ? configuredProvider.trim().toLowerCase(Locale.ROOT)
            : "gemini";

        this.timeLimiter = TimeLimiter.of("ai-analysis", TimeLimiterConfig.custom()
            .timeoutDuration(Duration.ofSeconds(Math.max(5, timeoutSeconds)))
            .cancelRunningFuture(true)
            .build());

        this.circuitBreaker = CircuitBreaker.of("ai-analysis", CircuitBreakerConfig.custom()
            .slidingWindowSize(8)
            .failureRateThreshold(50.0f)
            .waitDurationInOpenState(Duration.ofSeconds(45))
            .permittedNumberOfCallsInHalfOpenState(2)
            .build());
    }

    @Override
    public ChartVisionResult analyzeChartImage(ChartVisionRequest request) {
        assertNotInsideTransaction();
        if ("disabled".equals(configuredProvider)) {
            return new ChartVisionResult.ProviderUnavailable(
                "Serviço de análise por IA está desabilitado nesta configuração.",
                "DISABLED"
            );
        }

        return executeProtected(
            () -> routeVision(request),
            () -> new ChartVisionResult.ProviderUnavailable(
                "Tempo limite ou indisponibilidade temporária na análise visual por IA. Tente novamente em instantes.",
                configuredProvider.toUpperCase(Locale.ROOT)
            )
        );
    }

    @Override
    public TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request) {
        assertNotInsideTransaction();
        if ("disabled".equals(configuredProvider)) {
            return new TextSynthesisResult.UnavailableFallbackRequired("AI_DISABLED");
        }

        return executeProtected(
            () -> routeText(request),
            () -> new TextSynthesisResult.UnavailableFallbackRequired("AI_TIMEOUT_OR_CIRCUIT_OPEN")
        );
    }

    private ChartVisionResult routeVision(ChartVisionRequest request) {
        return switch (configuredProvider) {
            case "ollama" -> ollamaAdapter.analyzeChartImage(request);
            case "gemini-then-ollama" -> {
                ChartVisionResult primary = geminiAdapter.analyzeChartImage(request);
                if ((primary instanceof ChartVisionResult.QuotaExceeded
                    || primary instanceof ChartVisionResult.ProviderUnavailable)
                    && ollamaAdapter.isConfigured()) {
                    yield ollamaAdapter.analyzeChartImage(request);
                }
                yield primary;
            }
            default -> geminiAdapter.analyzeChartImage(request);
        };
    }

    private TextSynthesisResult routeText(TextSynthesisRequest request) {
        return switch (configuredProvider) {
            case "ollama" -> ollamaAdapter.synthesizeGroundedText(request);
            case "gemini-then-ollama" -> {
                TextSynthesisResult primary = geminiAdapter.synthesizeGroundedText(request);
                if (primary instanceof TextSynthesisResult.UnavailableFallbackRequired
                    && ollamaAdapter.isConfigured()) {
                    yield ollamaAdapter.synthesizeGroundedText(request);
                }
                yield primary;
            }
            default -> geminiAdapter.synthesizeGroundedText(request);
        };
    }

    private <T> T executeProtected(Supplier<T> supplier, Supplier<T> fallback) {
        try {
            return circuitBreaker.executeCallable(() ->
                timeLimiter.executeFutureSupplier(() -> CompletableFuture.supplyAsync(supplier, virtualExecutor))
            );
        } catch (Exception ex) {
            log.warn("AI analysis resilience guard triggered fallback: {}", ex.getMessage());
            return fallback.get();
        }
    }

    private void assertNotInsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                "AiAnalysisPort MUST NOT be invoked inside an active @Transactional database transaction");
        }
    }
}
