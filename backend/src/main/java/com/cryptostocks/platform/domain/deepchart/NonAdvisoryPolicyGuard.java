package com.cryptostocks.platform.domain.deepchart;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure domain guardrail enforcing Constitution Principle VI / Gate G8 / FR-017:
 * strictly informative, non-advisory technical language and mandatory disclaimer on every reading.
 */
public final class NonAdvisoryPolicyGuard {

    public static final String MANDATORY_DISCLAIMER_PT_BR =
        "Leitura técnica automatizada de caráter estritamente informativo e educacional. "
            + "Não constitui recomendação de compra, venda, alocação ou aconselhamento financeiro. "
            + "Toda decisão operacional é de responsabilidade exclusiva do usuário.";

    private static final String NEUTRAL_REPLACEMENT = "movimento técnico observado em caráter informativo";

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\\t\\n\\r]]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final List<Pattern> PRESCRIPTIVE_PATTERNS = List.of(
        Pattern.compile(
            "(?iu)\\b(compre\\s+agora|compra\\s+forte|recomendamos\\s+comprar|recomendo\\s+comprar"
                + "|recomenda[cç][aã]o\\s+de\\s+compra|hora\\s+de\\s+comprar|momento\\s+de\\s+comprar"
                + "|entre\\s+comprado|abra\\s+posi[cç][aã]o\\s+comprada|sinal\\s+de\\s+compra"
                + "|voc[eê]\\s+deve\\s+comprar|deve\\s+comprar|vale\\s+comprar\\s+agora)\\b"
        ),
        Pattern.compile(
            "(?iu)\\b(venda\\s+agora|venda\\s+imediatamente|venda\\s+forte|recomendamos\\s+vender"
                + "|recomendo\\s+vender|recomenda[cç][aã]o\\s+de\\s+venda|hora\\s+de\\s+vender"
                + "|momento\\s+de\\s+vender|entre\\s+vendido|abra\\s+posi[cç][aã]o\\s+vendida"
                + "|sinal\\s+de\\s+venda|voc[eê]\\s+deve\\s+vender|deve\\s+vender|saia\\s+imediatamente)\\b"
        ),
        Pattern.compile(
            "(?iu)\\b(alvo\\s+garantido|lucro\\s+garantido|retorno\\s+garantido|ganho\\s+garantido"
                + "|sem\\s+risco|risco\\s+zero|garantia\\s+de\\s+alta|garantia\\s+de\\s+lucro"
                + "|certeza\\s+de\\s+valoriza[cç][aã]o)\\b"
        ),
        Pattern.compile(
            "(?iu)\\b(strong\\s+buy|buy\\s+now|strong\\s+sell|sell\\s+now|we\\s+recommend\\s+buying"
                + "|we\\s+recommend\\s+selling|you\\s+should\\s+buy|you\\s+should\\s+sell"
                + "|guaranteed\\s+profit|guaranteed\\s+target|guaranteed\\s+return|risk[- ]free)\\b"
        )
    );

    public boolean containsPrescriptiveLanguage(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC);
        for (Pattern pattern : PRESCRIPTIVE_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return true;
            }
        }
        return false;
    }

    public String sanitizeText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String cleaned = Normalizer.normalize(rawText, Normalizer.Form.NFC)
            .replace("<", "")
            .replace(">", "");
        cleaned = CONTROL_CHARS.matcher(cleaned).replaceAll("");
        for (Pattern pattern : PRESCRIPTIVE_PATTERNS) {
            cleaned = pattern.matcher(cleaned).replaceAll(NEUTRAL_REPLACEMENT);
        }
        return WHITESPACE.matcher(cleaned).replaceAll(" ").trim();
    }

    public String ensureDisclaimer(String candidateDisclaimer) {
        if (candidateDisclaimer == null || candidateDisclaimer.isBlank()) {
            return MANDATORY_DISCLAIMER_PT_BR;
        }
        String cleaned = sanitizeText(candidateDisclaimer);
        if (cleaned.isBlank() || containsPrescriptiveLanguage(candidateDisclaimer)) {
            return MANDATORY_DISCLAIMER_PT_BR;
        }
        String lower = cleaned.toLowerCase();
        boolean statesInformational = lower.contains("informativo") || lower.contains("educacional");
        boolean statesNonAdvisory = lower.contains("não constitui recomendação")
            || lower.contains("nao constitui recomendacao")
            || lower.contains("aconselhamento financeiro");
        if (!statesInformational || !statesNonAdvisory) {
            return MANDATORY_DISCLAIMER_PT_BR;
        }
        return cleaned;
    }

    public ChartReading sanitizeReading(ChartReading reading) {
        if (reading == null) {
            return ChartReading.empty();
        }
        List<ChartReading.ObservedPattern> cleanPatterns = reading.observedPatterns().stream()
            .map(p -> new ChartReading.ObservedPattern(
                sanitizeOrFallback(p.name(), "Padrão técnico observado"),
                sanitizeText(p.description()),
                p.confidenceLabel()
            ))
            .toList();

        List<ChartReading.PriceRegion> cleanSupports = reading.supportRegions().stream()
            .map(r -> new ChartReading.PriceRegion(
                r.priceLow(),
                r.priceHigh(),
                sanitizeOrFallback(r.note(), "Região de suporte observada no eixo de preços")
            ))
            .toList();

        List<ChartReading.PriceRegion> cleanResistances = reading.resistanceRegions().stream()
            .map(r -> new ChartReading.PriceRegion(
                r.priceLow(),
                r.priceHigh(),
                sanitizeOrFallback(r.note(), "Região de resistência observada no eixo de preços")
            ))
            .toList();

        String cleanSummary = reading.technicalSummary() == null
            ? null
            : sanitizeText(reading.technicalSummary());
        String cleanPartialNotice = reading.partialScaleNotice() == null
            ? null
            : sanitizeText(reading.partialScaleNotice());

        return new ChartReading(
            reading.detectedSymbol(),
            reading.detectedTimeframe(),
            reading.priceScaleDetected(),
            reading.predominantTrend(),
            cleanPatterns,
            cleanSupports,
            cleanResistances,
            cleanSummary,
            cleanPartialNotice
        );
    }

    private String sanitizeOrFallback(String raw, String fallback) {
        String cleaned = sanitizeText(raw);
        return cleaned.isBlank() ? fallback : cleaned;
    }
}
