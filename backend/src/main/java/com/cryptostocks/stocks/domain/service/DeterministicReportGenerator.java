package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Deterministic PT-BR generator for Daily Market Reports (PRE_MARKET / MARKET_CLOSE).
 * Ensures 100% weekday publication reliability even when AI providers are unavailable (SC-009).
 */
public final class DeterministicReportGenerator {

    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record MacroSummaryFact(String displayName, BigDecimal currentValue, BigDecimal dailyChangePct) {
    }

    public record StockHighlightFact(String ticker, String companyName, BigDecimal dailyChangePct, String sectorNamePt) {
    }

    public record GeneratedReportDraft(
        String titlePtBr,
        String executiveSummaryPtBr,
        List<HighlightContext> highlights,
        String nonAdvisoryDisclaimer
    ) {
    }

    public record HighlightContext(
        String ticker,
        String companyName,
        BigDecimal dailyChangePct,
        String contextPtBr
    ) {
    }

    public GeneratedReportDraft generate(
        LocalDate tradingDate,
        ReportEditionType editionType,
        List<MacroSummaryFact> macroFacts,
        List<StockHighlightFact> topMovers
    ) {
        String dateLabel = tradingDate.format(BR_DATE);
        String title = String.format(
            "Relatório %s — Mercado Americano (%s)",
            editionType.labelPt(), dateLabel
        );

        StringBuilder summary = new StringBuilder();
        summary.append("Resumo informativo de ").append(editionType.labelPt().toLowerCase())
            .append(" para o pregão americano de ").append(dateLabel).append(". ");

        if (macroFacts != null && !macroFacts.isEmpty()) {
            summary.append("Referências macro monitoradas: ");
            for (int i = 0; i < macroFacts.size(); i++) {
                MacroSummaryFact m = macroFacts.get(i);
                if (i > 0) {
                    summary.append("; ");
                }
                summary.append(m.displayName()).append(" em ").append(format(m.currentValue()))
                    .append(" (").append(sign(m.dailyChangePct())).append(format(m.dailyChangePct())).append("%)");
            }
            summary.append(". ");
        } else {
            summary.append("Indicadores macroeconômicos aguardando atualização de referência do pregão. ");
        }

        List<HighlightContext> highlights = (topMovers == null ? List.<StockHighlightFact>of() : topMovers)
            .stream()
            .limit(6)
            .map(mover -> new HighlightContext(
                mover.ticker(),
                mover.companyName(),
                mover.dailyChangePct(),
                String.format(
                    "%s (%s) registrou variação de %s%s%% no recorte monitorado do setor de %s.",
                    mover.ticker(),
                    mover.companyName(),
                    sign(mover.dailyChangePct()),
                    format(mover.dailyChangePct()),
                    mover.sectorNamePt()
                )
            ))
            .toList();

        if (!highlights.isEmpty()) {
            summary.append("Entre os destaques do universo Top 200 EUA estão ");
            for (int i = 0; i < Math.min(3, highlights.size()); i++) {
                HighlightContext h = highlights.get(i);
                if (i > 0) {
                    summary.append(", ");
                }
                summary.append(h.ticker()).append(" (").append(sign(h.dailyChangePct()))
                    .append(format(h.dailyChangePct())).append("%)");
            }
            summary.append(".");
        }

        return new GeneratedReportDraft(
            title,
            summary.toString(),
            highlights,
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT
        );
    }

    private String sign(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0 ? "+" : "";
    }

    private String format(BigDecimal value) {
        if (value == null) {
            return "0,00";
        }
        return value.setScale(2, RoundingMode.HALF_EVEN).toPlainString().replace('.', ',');
    }
}
