package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Deterministic PT-BR narrator for Acceleration cards — 100% grounded in real numbers, strictly non-advisory.
 */
public final class DeterministicAccelerationNarrator {

    public String narrate(StockInstrument instrument, StockQuoteSnapshot quote, AccelerationScore score) {
        StringBuilder sb = new StringBuilder();
        sb.append(instrument.ticker())
            .append(" (").append(instrument.companyName()).append(") registra pontuação de aceleração ")
            .append(score.score()).append("/100 no estágio informativo ")
            .append(score.stageLabelPt()).append(". ");
        sb.append("Negocia a US$ ")
            .append(format(quote.priceUsd())).append(" (")
            .append(quote.dailyChangePct().compareTo(BigDecimal.ZERO) >= 0 ? "+" : "")
            .append(format(quote.dailyChangePct())).append("% no pregão)");
        if (quote.distanceFromHighPct() != null) {
            sb.append(", a ").append(format(quote.distanceFromHighPct())).append("% da máxima de 52 semanas");
        }
        if (quote.rsi14() != null) {
            sb.append(", com RSI-14 em ").append(format(quote.rsi14()));
        }
        if (score.relativeVolumeRatio() != null) {
            sb.append(" e volume relativo de ").append(format(score.relativeVolumeRatio())).append("x");
        }
        sb.append(". Leitura estritamente informativa baseada em indicadores públicos.");
        return sb.toString();
    }

    private String format(BigDecimal val) {
        return val.setScale(2, RoundingMode.HALF_EVEN).toPlainString().replace('.', ',');
    }
}
