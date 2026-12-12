package com.cryptostocks.shared.port;

import java.math.BigDecimal;
import java.util.List;

public interface AiAnalysisPort {

    /**
     * Leitura multimodal sob demanda de imagem de gráfico já sanitizada (Deep Chart - 007).
     * DEVE ser chamada exclusivamente FORA de transações @Transactional.
     */
    ChartVisionResult analyzeChartImage(ChartVisionRequest request);

    /**
     * Síntese textual estruturada opcional para 004 (Stocks) e 006 (Análise Técnica),
     * sempre acompanhada de fallback determinístico obrigatório no módulo chamador.
     */
    TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request);

    record ChartVisionRequest(
        byte[] sanitizedImageBytes,
        String sanitizedMimeType,
        String marketHint,
        String locale
    ) {}

    sealed interface ChartVisionResult permits
        ChartVisionResult.Success,
        ChartVisionResult.PartialNoPriceScale,
        ChartVisionResult.RejectedNotChart,
        ChartVisionResult.RejectedUnreadable,
        ChartVisionResult.QuotaExceeded,
        ChartVisionResult.ProviderUnavailable {

        record PriceRegion(BigDecimal priceLow, BigDecimal priceHigh, String note) {}

        record ObservedPattern(String name, String description, String confidenceLabel) {}

        record Success(
            String detectedSymbol,
            String detectedTimeframe,
            String predominantTrend,
            List<ObservedPattern> patterns,
            List<PriceRegion> supportRegions,
            List<PriceRegion> resistanceRegions,
            String technicalSummary,
            String providerName,
            String modelName
        ) implements ChartVisionResult {}

        record PartialNoPriceScale(
            String detectedSymbol,
            String detectedTimeframe,
            String predominantTrend,
            List<ObservedPattern> patterns,
            String technicalSummary,
            String partialScaleNotice,
            String providerName,
            String modelName
        ) implements ChartVisionResult {}

        record RejectedNotChart(String reasonPtBr, String guidancePtBr) implements ChartVisionResult {}

        record RejectedUnreadable(String reasonPtBr, String guidancePtBr) implements ChartVisionResult {}

        record QuotaExceeded(String messagePtBr, int retryAfterSeconds, String providerName) implements ChartVisionResult {}

        record ProviderUnavailable(String messagePtBr, String providerName) implements ChartVisionResult {}
    }

    record TextSynthesisRequest(
        String moduleKey,
        String promptTemplateKey,
        String groundedFactsJson,
        String locale
    ) {}

    sealed interface TextSynthesisResult permits
        TextSynthesisResult.Generated,
        TextSynthesisResult.UnavailableFallbackRequired {

        record Generated(String contentPtBr, String providerName, String modelName) implements TextSynthesisResult {}

        record UnavailableFallbackRequired(String reasonCode) implements TextSynthesisResult {}
    }
}
