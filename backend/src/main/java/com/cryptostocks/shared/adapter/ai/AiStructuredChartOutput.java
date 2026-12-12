package com.cryptostocks.shared.adapter.ai;

import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionResult;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Structured JSON schema bound by Spring AI BeanOutputConverter for multimodal Deep Chart reading.
 * All numeric price bounds are received as exact decimal strings and parsed into BigDecimal.
 */
record AiStructuredChartOutput(
    boolean isMarketChart,
    boolean isLegible,
    boolean priceScaleDetected,
    String detectedSymbol,
    String detectedTimeframe,
    String predominantTrend,
    List<PatternDto> observedPatterns,
    List<PriceRegionDto> supportRegions,
    List<PriceRegionDto> resistanceRegions,
    String technicalSummary,
    String rejectionGuidancePtBr
) {
    record PatternDto(String name, String description, String confidenceLabel) {}

    record PriceRegionDto(String priceLow, String priceHigh, String note) {}

    ChartVisionResult toResult(String providerName, String modelName, TextSanitizerPort sanitizer) {
        if (!isMarketChart) {
            String guidance = rejectionGuidancePtBr != null && !rejectionGuidancePtBr.isBlank()
                ? sanitizer.toStrictPlainText(rejectionGuidancePtBr, 480)
                : "Envie uma captura nítida de um gráfico financeiro (velas ou linhas) contendo eixo de tempo e preços.";
            return new ChartVisionResult.RejectedNotChart(
                "A imagem enviada não corresponde a um gráfico de mercado financeiro.",
                guidance
            );
        }
        if (!isLegible) {
            String guidance = rejectionGuidancePtBr != null && !rejectionGuidancePtBr.isBlank()
                ? sanitizer.toStrictPlainText(rejectionGuidancePtBr, 480)
                : "A captura está excessivamente borrada ou cortada. Refaça o print em tela inteira com boa nitidez.";
            return new ChartVisionResult.RejectedUnreadable(
                "Não foi possível ler com clareza as velas ou a estrutura do gráfico enviado.",
                guidance
            );
        }

        String symbol = sanitizeOptional(detectedSymbol, 32, sanitizer);
        String timeframe = sanitizeOptional(detectedTimeframe, 24, sanitizer);
        String trend = normalizeTrend(predominantTrend);
        List<ChartVisionResult.ObservedPattern> patterns = mapPatterns(observedPatterns, sanitizer);
        String summary = sanitizer.enforceNonAdvisoryTone(
            technicalSummary != null ? technicalSummary : "Leitura visual concluída com base nos elementos visíveis do gráfico."
        );

        if (!priceScaleDetected) {
            return new ChartVisionResult.PartialNoPriceScale(
                symbol,
                timeframe,
                trend,
                patterns,
                summary,
                "Eixo numérico de preços não identificado com clareza na imagem; leitura parcial apresentada sem níveis exatos de preço.",
                providerName,
                modelName
            );
        }

        List<ChartVisionResult.PriceRegion> supports = mapPriceRegions(supportRegions, sanitizer);
        List<ChartVisionResult.PriceRegion> resistances = mapPriceRegions(resistanceRegions, sanitizer);

        return new ChartVisionResult.Success(
            symbol,
            timeframe,
            trend,
            patterns,
            supports,
            resistances,
            summary,
            providerName,
            modelName
        );
    }

    private static String sanitizeOptional(String value, int maxLen, TextSanitizerPort sanitizer) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String cleaned = sanitizer.toStrictPlainText(value, maxLen);
        return cleaned.isBlank() ? null : cleaned;
    }

    private static String normalizeTrend(String raw) {
        if (raw == null) {
            return "INCONCLUSIVE";
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "BULLISH", "BEARISH", "SIDEWAYS", "INCONCLUSIVE" -> upper;
            default -> "INCONCLUSIVE";
        };
    }

    private static List<ChartVisionResult.ObservedPattern> mapPatterns(
        List<PatternDto> raw,
        TextSanitizerPort sanitizer
    ) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<ChartVisionResult.ObservedPattern> result = new ArrayList<>();
        for (PatternDto dto : raw) {
            if (dto == null || dto.name() == null || dto.name().isBlank()) {
                continue;
            }
            String confidence = dto.confidenceLabel() == null ? "MEDIA"
                : switch (dto.confidenceLabel().trim().toUpperCase(Locale.ROOT)) {
                    case "ALTA", "MEDIA", "BAIXA" -> dto.confidenceLabel().trim().toUpperCase(Locale.ROOT);
                    default -> "MEDIA";
                };
            result.add(new ChartVisionResult.ObservedPattern(
                sanitizer.toStrictPlainText(dto.name(), 120),
                sanitizer.enforceNonAdvisoryTone(dto.description() != null ? dto.description() : ""),
                confidence
            ));
        }
        return List.copyOf(result);
    }

    private static List<ChartVisionResult.PriceRegion> mapPriceRegions(
        List<PriceRegionDto> raw,
        TextSanitizerPort sanitizer
    ) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<ChartVisionResult.PriceRegion> result = new ArrayList<>();
        for (PriceRegionDto dto : raw) {
            if (dto == null) {
                continue;
            }
            BigDecimal low = parsePositiveDecimal(dto.priceLow());
            BigDecimal high = parsePositiveDecimal(dto.priceHigh());
            if (low == null || high == null) {
                continue;
            }
            BigDecimal min = low.compareTo(high) <= 0 ? low : high;
            BigDecimal max = low.compareTo(high) <= 0 ? high : low;
            result.add(new ChartVisionResult.PriceRegion(
                min,
                max,
                sanitizer.enforceNonAdvisoryTone(dto.note() != null ? dto.note() : "Região observada no eixo visível")
            ));
        }
        return List.copyOf(result);
    }

    private static BigDecimal parsePositiveDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            String normalized = value.trim().replace(",", ".");
            BigDecimal parsed = new BigDecimal(normalized);
            return parsed.compareTo(BigDecimal.ZERO) > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
