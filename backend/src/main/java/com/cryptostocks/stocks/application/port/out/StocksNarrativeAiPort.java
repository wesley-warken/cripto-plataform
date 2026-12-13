package com.cryptostocks.stocks.application.port.out;

import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.HighlightContext;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.MacroSummaryFact;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.StockHighlightFact;
import java.time.LocalDate;
import java.util.List;

/**
 * Outbound port for grounded PT-BR narrative synthesis via shared AiAnalysisPort
 * with mandatory non-advisory guardrails and deterministic domain fallback.
 * MUST ALWAYS be invoked OUTSIDE any @Transactional boundary.
 */
public interface StocksNarrativeAiPort {

    QualitativeSynthesisResult synthesizeQualitative(StockInstrument instrument, StockQuoteSnapshot quote);

    AccelerationNarrativeResult synthesizeAcceleration(
        StockInstrument instrument,
        StockQuoteSnapshot quote,
        AccelerationScore score
    );

    ReportNarrativeResult synthesizeDailyReport(
        LocalDate tradingDate,
        ReportEditionType editionType,
        List<MacroSummaryFact> macroFacts,
        List<StockHighlightFact> topMovers
    );

    record QualitativeSynthesisResult(
        List<String> favorPoints,
        List<String> attentionPoints,
        List<String> riskPoints,
        GenerationSource generationSource,
        String nonAdvisoryDisclaimer
    ) {
    }

    record AccelerationNarrativeResult(
        String explanationPtBr,
        GenerationSource generationSource,
        String nonAdvisoryDisclaimer
    ) {
    }

    record ReportNarrativeResult(
        String titlePtBr,
        String executiveSummaryPtBr,
        List<HighlightContext> highlights,
        GenerationSource generationSource,
        String nonAdvisoryDisclaimer
    ) {
    }
}
