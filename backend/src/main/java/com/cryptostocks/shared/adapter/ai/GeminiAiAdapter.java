package com.cryptostocks.shared.adapter.ai;

import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionResult;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisResult;
import com.cryptostocks.shared.port.TextSanitizerPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;

/**
 * Spring AI 2.0.2 Google GenAI (Gemini Free Vision / gemini-2.5-flash) adapter.
 * Must always be invoked OUTSIDE @Transactional boundaries.
 */
@Component
public class GeminiAiAdapter {

    private static final Logger log = LoggerFactory.getLogger(GeminiAiAdapter.class);
    public static final String PROVIDER_NAME = "GEMINI_FREE";

    private static final String CHART_SYSTEM_PROMPT = """
        Você é um analista técnico descritivo e estritamente informativo (NÃO consultivo).
        Analise a imagem enviada e responda EXCLUSIVAMENTE no JSON estruturado solicitado.
        Regras obrigatórias:
        1. NUNCA emita recomendações de compra, venda, entrada, saída ou alocação.
        2. NUNCA invente níveis de preço se o eixo numérico não estiver claramente legível (marque priceScaleDetected=false e retorne supportRegions=[] e resistanceRegions=[]).
        3. Se a imagem não for um gráfico financeiro, marque isMarketChart=false.
        4. Se a imagem estiver borrada ou ilegível, marque isLegible=false.
        5. Responda technicalSummary em português do Brasil (pt-BR), claro e objetivo.
        """;

    private final ObjectProvider<GoogleGenAiChatModel> chatModelProvider;
    private final TextSanitizerPort textSanitizer;
    private final String apiKey;
    private final String modelName;

    public GeminiAiAdapter(
        ObjectProvider<GoogleGenAiChatModel> chatModelProvider,
        TextSanitizerPort textSanitizer,
        @Value("${spring.ai.google.genai.api-key:}") String apiKey,
        @Value("${app.ai.gemini.model:gemini-2.5-flash}") String modelName
    ) {
        this.chatModelProvider = chatModelProvider;
        this.textSanitizer = textSanitizer;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.modelName = modelName;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && chatModelProvider.getIfAvailable() != null;
    }

    public ChartVisionResult analyzeChartImage(ChartVisionRequest request) {
        GoogleGenAiChatModel model = chatModelProvider.getIfAvailable();
        if (apiKey.isBlank() || model == null) {
            return new ChartVisionResult.ProviderUnavailable(
                "Provedor Gemini Free não configurado (defina GEMINI_API_KEY ou habilite o perfil local-ai Ollama).",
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
                + ". Idioma de saída: " + request.locale()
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
                    "Resposta vazia recebida do modelo de visão.",
                    PROVIDER_NAME
                );
            }
            return parsed.toResult(PROVIDER_NAME, modelName, textSanitizer);
        } catch (RuntimeException ex) {
            if (isQuotaOrRateLimitError(ex)) {
                log.warn("Gemini Free quota/rate limit reached: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
                return new ChartVisionResult.QuotaExceeded(
                    "A cota gratuita de análise de imagens foi temporariamente atingida. Sua imagem permanece salva na pré-visualização — clique em Tentar novamente em instantes ou alterne para o provedor local Ollama.",
                    60,
                    PROVIDER_NAME
                );
            }
            log.warn("Gemini Free chart analysis failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return new ChartVisionResult.ProviderUnavailable(
                "Não foi possível concluir a leitura via Gemini Free no momento.",
                PROVIDER_NAME
            );
        }
    }

    public TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request) {
        GoogleGenAiChatModel model = chatModelProvider.getIfAvailable();
        if (apiKey.isBlank() || model == null) {
            return new TextSynthesisResult.UnavailableFallbackRequired("GEMINI_NOT_CONFIGURED");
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
            String reason = isQuotaOrRateLimitError(ex) ? "GEMINI_QUOTA_EXCEEDED" : "GEMINI_UNAVAILABLE";
            log.warn("Gemini synthesis fallback triggered ({}): {}", reason, textSanitizer.sanitizeForLog(ex.getMessage()));
            return new TextSynthesisResult.UnavailableFallbackRequired(reason);
        }
    }

    private boolean isQuotaOrRateLimitError(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            String msg = cursor.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase();
                if (lower.contains("429")
                    || lower.contains("quota")
                    || lower.contains("resource_exhausted")
                    || lower.contains("rate limit")) {
                    return true;
                }
            }
            cursor = cursor.getCause();
        }
        return false;
    }
}
