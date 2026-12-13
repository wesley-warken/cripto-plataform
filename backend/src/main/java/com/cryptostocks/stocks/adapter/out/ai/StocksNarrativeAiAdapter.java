package com.cryptostocks.stocks.adapter.out.ai;

import com.cryptostocks.shared.port.AiAnalysisPort;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.TextSynthesisResult;
import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.application.port.out.StocksNarrativeAiPort;
import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.service.DeterministicAccelerationNarrator;
import com.cryptostocks.stocks.domain.service.DeterministicQualitativeGenerator;
import com.cryptostocks.stocks.domain.service.DeterministicQualitativeGenerator.QualitativeBlocks;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.GeneratedReportDraft;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.MacroSummaryFact;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.StockHighlightFact;
import com.cryptostocks.stocks.domain.service.NarrativeGuardrailValidator;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Delegates optional grounded PT-BR synthesis to shared AiAnalysisPort (Spring AI 2.0.2: Gemini/Ollama),
 * enforces NarrativeGuardrailValidator (Gate G8), and deterministically falls back on any outage,
 * quota exhaustion, timeout, malformed JSON, or prescriptive language violation.
 */
@Component
public class StocksNarrativeAiAdapter implements StocksNarrativeAiPort {

    private final AiAnalysisPort aiAnalysisPort;
    private final TextSanitizerPort textSanitizer;
    private final JsonMapper jsonMapper;
    private final NarrativeGuardrailValidator guardrailValidator;
    private final DeterministicQualitativeGenerator qualitativeFallback;
    private final DeterministicAccelerationNarrator accelerationFallback;
    private final DeterministicReportGenerator reportFallback;
    private final CircuitBreaker aiCircuitBreaker;

    public StocksNarrativeAiAdapter(
        AiAnalysisPort aiAnalysisPort,
        TextSanitizerPort textSanitizer,
        JsonMapper jsonMapper
    ) {
        this.aiAnalysisPort = aiAnalysisPort;
        this.textSanitizer = textSanitizer;
        this.jsonMapper = jsonMapper;
        this.guardrailValidator = new NarrativeGuardrailValidator();
        this.qualitativeFallback = new DeterministicQualitativeGenerator();
        this.accelerationFallback = new DeterministicAccelerationNarrator();
        this.reportFallback = new DeterministicReportGenerator();
        this.aiCircuitBreaker = CircuitBreaker.of(
            "stocksAiNarrative",
            CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(60))
                .build()
        );
    }

    @Override
    public QualitativeSynthesisResult synthesizeQualitative(StockInstrument instrument, StockQuoteSnapshot quote) {
        QualitativeBlocks fallback = qualitativeFallback.generate(instrument, quote);
        try {
            Map<String, Object> facts = new LinkedHashMap<>();
            facts.put("ticker", instrument.ticker());
            facts.put("companyName", instrument.companyName());
            facts.put("sectorNamePt", instrument.sectorNamePt());
            facts.put("priceUsd", quote.priceUsd().toPlainString());
            facts.put("dailyChangePct", quote.dailyChangePct().toPlainString());
            facts.put("change12mPct", quote.change12mPct() != null ? quote.change12mPct().toPlainString() : null);
            facts.put("peRatio", quote.peRatio() != null ? quote.peRatio().toPlainString() : null);
            facts.put("roePct", quote.roePct() != null ? quote.roePct().toPlainString() : null);
            facts.put("rsi14", quote.rsi14() != null ? quote.rsi14().toPlainString() : null);
            facts.put("distanceFromHighPct", quote.distanceFromHighPct() != null ? quote.distanceFromHighPct().toPlainString() : null);
            facts.put("shortInterestPct", quote.shortInterestPct() != null ? quote.shortInterestPct().toPlainString() : null);

            TextSynthesisResult result = invokeAi("stocks_qualitative_blocks_ptbr", facts);
            if (result instanceof TextSynthesisResult.Generated generated) {
                JsonNode root = jsonMapper.readTree(generated.contentPtBr());
                List<String> favor = extractSanitizedArray(root.path("favorPoints"));
                List<String> attention = extractSanitizedArray(root.path("attentionPoints"));
                List<String> risk = extractSanitizedArray(root.path("riskPoints"));
                if (guardrailValidator.areAllCompliant(favor)
                    && guardrailValidator.areAllCompliant(attention)
                    && guardrailValidator.areAllCompliant(risk)) {
                    return new QualitativeSynthesisResult(
                        favor,
                        attention,
                        risk,
                        resolveSource(generated.providerName()),
                        StocksConstants.NON_ADVISORY_DISCLAIMER_PT
                    );
                }
            }
        } catch (RuntimeException ignored) {
            // Deterministic fallback guarantees availability without leaking internal errors
        }
        return new QualitativeSynthesisResult(
            fallback.favorPoints(),
            fallback.attentionPoints(),
            fallback.riskPoints(),
            GenerationSource.DETERMINISTIC_FALLBACK,
            fallback.nonAdvisoryDisclaimer()
        );
    }

    @Override
    public AccelerationNarrativeResult synthesizeAcceleration(
        StockInstrument instrument,
        StockQuoteSnapshot quote,
        AccelerationScore score
    ) {
        String fallbackText = accelerationFallback.narrate(instrument, quote, score);
        try {
            Map<String, Object> facts = new LinkedHashMap<>();
            facts.put("ticker", instrument.ticker());
            facts.put("companyName", instrument.companyName());
            facts.put("score", score.score());
            facts.put("stageLabelPt", score.stageLabelPt());
            facts.put("priceUsd", quote.priceUsd().toPlainString());
            facts.put("dailyChangePct", quote.dailyChangePct().toPlainString());
            facts.put("rsi14", quote.rsi14() != null ? quote.rsi14().toPlainString() : null);
            facts.put("distanceFromHighPct", quote.distanceFromHighPct() != null ? quote.distanceFromHighPct().toPlainString() : null);

            TextSynthesisResult result = invokeAi("stocks_acceleration_explanation_ptbr", facts);
            if (result instanceof TextSynthesisResult.Generated generated) {
                String sanitized = textSanitizer.enforceNonAdvisoryTone(
                    textSanitizer.toStrictPlainText(generated.contentPtBr(), 900)
                );
                if (guardrailValidator.isCompliant(sanitized)) {
                    return new AccelerationNarrativeResult(
                        sanitized,
                        resolveSource(generated.providerName()),
                        StocksConstants.NON_ADVISORY_DISCLAIMER_PT
                    );
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back deterministically
        }
        return new AccelerationNarrativeResult(
            fallbackText,
            GenerationSource.DETERMINISTIC_FALLBACK,
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT
        );
    }

    @Override
    public ReportNarrativeResult synthesizeDailyReport(
        LocalDate tradingDate,
        ReportEditionType editionType,
        List<MacroSummaryFact> macroFacts,
        List<StockHighlightFact> topMovers
    ) {
        GeneratedReportDraft draft = reportFallback.generate(tradingDate, editionType, macroFacts, topMovers);
        try {
            Map<String, Object> facts = new LinkedHashMap<>();
            facts.put("tradingDate", tradingDate.toString());
            facts.put("editionType", editionType.name());
            facts.put("macroFacts", macroFacts);
            facts.put("topMovers", topMovers);

            TextSynthesisResult result = invokeAi("stocks_daily_report_ptbr", facts);
            if (result instanceof TextSynthesisResult.Generated generated) {
                String sanitized = textSanitizer.enforceNonAdvisoryTone(
                    textSanitizer.toStrictPlainText(generated.contentPtBr(), 2400)
                );
                if (guardrailValidator.isCompliant(sanitized)) {
                    return new ReportNarrativeResult(
                        draft.titlePtBr(),
                        sanitized,
                        draft.highlights(),
                        resolveSource(generated.providerName()),
                        StocksConstants.NON_ADVISORY_DISCLAIMER_PT
                    );
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back deterministically
        }
        return new ReportNarrativeResult(
            draft.titlePtBr(),
            draft.executiveSummaryPtBr(),
            draft.highlights(),
            GenerationSource.DETERMINISTIC_FALLBACK,
            draft.nonAdvisoryDisclaimer()
        );
    }

    private TextSynthesisResult invokeAi(String templateKey, Map<String, Object> facts) {
        String payloadJson = jsonMapper.writeValueAsString(facts);
        TextSynthesisRequest request = new TextSynthesisRequest("stocks", templateKey, payloadJson, "pt-BR");
        return aiCircuitBreaker.executeSupplier(() -> aiAnalysisPort.synthesizeGroundedText(request));
    }

    private List<String> extractSanitizedArray(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (JsonNode item : node) {
            if (item != null && item.isTextual()) {
                String cleaned = textSanitizer.enforceNonAdvisoryTone(
                    textSanitizer.toStrictPlainText(item.asText(), 360)
                );
                if (!cleaned.isBlank()) {
                    items.add(cleaned);
                }
            }
            if (items.size() == 4) {
                break;
            }
        }
        return List.copyOf(items);
    }

    private GenerationSource resolveSource(String providerName) {
        if (providerName == null) {
            return GenerationSource.DETERMINISTIC_FALLBACK;
        }
        String lower = providerName.toLowerCase(Locale.ROOT);
        if (lower.contains("ollama")) {
            return GenerationSource.AI_OLLAMA;
        }
        if (lower.contains("gemini") || lower.contains("google")) {
            return GenerationSource.AI_GEMINI;
        }
        return GenerationSource.DETERMINISTIC_FALLBACK;
    }
}
