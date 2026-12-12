package com.cryptostocks.shared.adapter.ai;

import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionResult;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisResult;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;

/**
 * Spring AI 2.0.2 Local Ollama (qwen2.5vl:7b / gemma3:12b) multimodal & text synthesis adapter.
 * Enforces explicit local host allowlist (localhost / 127.0.0.1 / ollama) for SSRF safety.
 */
@Component
public class OllamaAiAdapter {

    private static final Logger log = LoggerFactory.getLogger(OllamaAiAdapter.class);
    public static final String PROVIDER_NAME = "OLLAMA_LOCAL";
    private static final Set<String> ALLOWED_LOCAL_OLLAMA_HOSTS = Set.of("localhost", "127.0.0.1", "ollama");

    private static final String CHART_SYSTEM_PROMPT = """
        Você é um analista técnico descritivo e estritamente informativo (NÃO consultivo).
        Responda EXCLUSIVAMENTE no JSON estruturado solicitado.
        Regras:
        1. NUNCA emita recomendação de compra, venda, entrada ou saída.
        2. Se o eixo de preços não estiver legível, marque priceScaleDetected=false e retorne supportRegions=[] e resistanceRegions=[].
        3. Se a imagem não for um gráfico financeiro, marque isMarketChart=false.
        4. Responda technicalSummary em pt-BR.
        """;

    private final ObjectProvider<OllamaChatModel> chatModelProvider;
    private final TextSanitizerPort textSanitizer;
    private final String baseUrl;
    private final String modelName;

    public OllamaAiAdapter(
        ObjectProvider<OllamaChatModel> chatModelProvider,
        TextSanitizerPort textSanitizer,
        @Value("${app.ai.ollama.base-url:http://localhost:11434}") String baseUrl,
        @Value("${app.ai.ollama.model:qwen2.5vl:7b}") String modelName
    ) {
        this.chatModelProvider = chatModelProvider;
        this.textSanitizer = textSanitizer;
        this.baseUrl = baseUrl;
        this.modelName = modelName;
    }

    public boolean isConfigured() {
        return isAllowedOllamaUrl(baseUrl) && chatModelProvider.getIfAvailable() != null;
    }

    public ChartVisionResult analyzeChartImage(ChartVisionRequest request) {
        if (!isAllowedOllamaUrl(baseUrl)) {
            return new ChartVisionResult.ProviderUnavailable(
                "URL do provedor Ollama fora da política local permitida.",
                PROVIDER_NAME
            );
        }
        OllamaChatModel model = chatModelProvider.getIfAvailable();
        if (model == null) {
            return new ChartVisionResult.ProviderUnavailable(
                "Provedor local Ollama indisponível nesta instância.",
                PROVIDER_NAME
            );
        }

        try {
            BeanOutputConverter<AiStructuredChartOutput> converter =
                new BeanOutputConverter<>(AiStructuredChartOutput.class);
            MimeType mimeType = MimeTypeUtils.parseMimeType(request.sanitizedMimeType());
            Media media = Media.builder()
                .mimeType(mimeType)
                .data(new ByteArrayResource(request.sanitizedImageBytes()))
                .build();

            String userPrompt = "Dica de mercado: " + request.marketHint()
                + ". Idioma: " + request.locale()
                + ".\n" + converter.getFormat();

            String rawContent = ChatClient.create(model)
                .prompt()
                .system(CHART_SYSTEM_PROMPT)
                .user(u -> u.text(userPrompt).media(media))
                .call()
                .content();

            AiStructuredChartOutput parsed = converter.convert(rawContent);
            if (parsed == null) {
                return new ChartVisionResult.ProviderUnavailable(
                    "Resposta vazia recebida do modelo local Ollama.",
                    PROVIDER_NAME
                );
            }
            return parsed.toResult(PROVIDER_NAME, modelName, textSanitizer);
        } catch (RuntimeException ex) {
            log.warn("Ollama local chart analysis unavailable: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return new ChartVisionResult.ProviderUnavailable(
                "O provedor local Ollama não respondeu a tempo. Verifique o serviço local ou tente novamente.",
                PROVIDER_NAME
            );
        }
    }

    public TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request) {
        if (!isAllowedOllamaUrl(baseUrl)) {
            return new TextSynthesisResult.UnavailableFallbackRequired("OLLAMA_HOST_NOT_ALLOWED");
        }
        OllamaChatModel model = chatModelProvider.getIfAvailable();
        if (model == null) {
            return new TextSynthesisResult.UnavailableFallbackRequired("OLLAMA_NOT_CONFIGURED");
        }
        try {
            String prompt = """
                Gere uma síntese objetiva, estritamente informativa e não-consultiva em português do Brasil (pt-BR),
                baseada EXCLUSIVAMENTE nos dados JSON fornecidos abaixo. Não invente números e não recomende compra ou venda.
                Módulo: %s | Template: %s
                Dados verificados: %s
                """.formatted(request.moduleKey(), request.promptTemplateKey(), request.groundedFactsJson());

            String content = ChatClient.create(model)
                .prompt()
                .user(prompt)
                .call()
                .content();

            if (content == null || content.isBlank()) {
                return new TextSynthesisResult.UnavailableFallbackRequired("EMPTY_RESPONSE");
            }
            return new TextSynthesisResult.Generated(
                textSanitizer.enforceNonAdvisoryTone(content),
                PROVIDER_NAME,
                modelName
            );
        } catch (RuntimeException ex) {
            log.warn("Ollama synthesis fallback triggered: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return new TextSynthesisResult.UnavailableFallbackRequired("OLLAMA_UNAVAILABLE");
        }
    }

    private boolean isAllowedOllamaUrl(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(candidate.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return false;
            }
            boolean validScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            return validScheme && ALLOWED_LOCAL_OLLAMA_HOSTS.contains(host.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
