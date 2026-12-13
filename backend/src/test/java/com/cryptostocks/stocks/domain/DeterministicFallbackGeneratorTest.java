package com.cryptostocks.stocks.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.service.DeterministicQualitativeGenerator;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.MacroSummaryFact;
import com.cryptostocks.stocks.domain.service.DeterministicReportGenerator.StockHighlightFact;
import com.cryptostocks.stocks.domain.service.NarrativeGuardrailValidator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DeterministicFallbackGeneratorTest {

    private final NarrativeGuardrailValidator guardrail = new NarrativeGuardrailValidator();

    @Test
    @DisplayName("NarrativeGuardrailValidator blocks prescriptive buy/sell advice and accepts grounded informational text")
    void shouldEnforceNonAdvisoryGuardrail() {
        assertThat(guardrail.isCompliant("Recomendamos comprar NVDA agora com alvo de preço garantido.")).isFalse();
        assertThat(guardrail.isCompliant("Strong buy signal detected.")).isFalse();
        assertThat(guardrail.isCompliant("NVDA negocia a US$ 138,45 com RSI-14 em 62,40 no pregão recente.")).isTrue();
    }

    @Test
    @DisplayName("DeterministicQualitativeGenerator produces 100% grounded PT-BR Favor/Attention/Risk blocks with non-advisory notice")
    void shouldGenerateGroundedQualitativeBlocks() {
        Instant now = Instant.parse("2026-12-01T15:00:00Z");
        StockInstrument inst = new StockInstrument(
            "NVDA", "NVIDIA Corporation", "0001045810", "NASDAQ",
            SectorCode.INFORMATION_TECHNOLOGY, "Tecnologia da Informação", "Semiconductors",
            LocalDate.of(1999, 1, 22), true, 1, true, null, now, now
        );
        StockQuoteSnapshot quote = new StockQuoteSnapshot(
            "NVDA", new BigDecimal("138.45"), new BigDecimal("135.00"), new BigDecimal("2.5556"),
            PriceDirection.UP, new BigDecimal("52000000"), new BigDecimal("40000000"), new BigDecimal("7199400000"),
            new BigDecimal("3400000000000"), LiquidityTier.MEGA, false,
            null, null, null, new BigDecimal("85.20"),
            new BigDecimal("48.10"), new BigDecimal("65.40"), new BigDecimal("143.00"), new BigDecimal("72.00"),
            new BigDecimal("98.61"), new BigDecimal("-3.18"), new BigDecimal("62.40"), new BigDecimal("132.00"), new BigDecimal("124.00"),
            18, LocalDate.of(2026, 12, 19), new BigDecimal("1.20"), new BigDecimal("1.10"), new BigDecimal("0.03"),
            MarketSessionState.OPEN, now, now, now
        );

        var blocks = new DeterministicQualitativeGenerator().generate(inst, quote);
        assertThat(blocks.favorPoints()).hasSizeBetween(2, 4);
        assertThat(blocks.attentionPoints()).hasSizeBetween(2, 4);
        assertThat(blocks.riskPoints()).hasSizeBetween(2, 4);
        assertThat(guardrail.areAllCompliant(blocks.favorPoints())).isTrue();
        assertThat(guardrail.areAllCompliant(blocks.attentionPoints())).isTrue();
        assertThat(guardrail.areAllCompliant(blocks.riskPoints())).isTrue();
        assertThat(guardrail.hasNonAdvisoryDisclaimer(blocks.nonAdvisoryDisclaimer())).isTrue();
    }

    @Test
    @DisplayName("DeterministicReportGenerator produces weekday report draft grounded in macro and stock highlights")
    void shouldGenerateGroundedDailyReport() {
        var draft = new DeterministicReportGenerator().generate(
            LocalDate.of(2026, 12, 1),
            ReportEditionType.PRE_MARKET,
            List.of(new MacroSummaryFact("S&P 500", new BigDecimal("6050.25"), new BigDecimal("0.42"))),
            List.of(new StockHighlightFact("NVDA", "NVIDIA Corporation", new BigDecimal("2.56"), "Tecnologia da Informação"))
        );

        assertThat(draft.titlePtBr()).contains("Pré-Mercado").contains("01/12/2026");
        assertThat(draft.executiveSummaryPtBr()).contains("S&P 500").contains("NVDA");
        assertThat(guardrail.isCompliant(draft.executiveSummaryPtBr())).isTrue();
        assertThat(guardrail.hasNonAdvisoryDisclaimer(draft.nonAdvisoryDisclaimer())).isTrue();
    }
}
