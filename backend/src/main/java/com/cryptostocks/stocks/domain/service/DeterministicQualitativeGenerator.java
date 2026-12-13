package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StockInstrument;
import com.cryptostocks.stocks.domain.model.StockQuoteSnapshot;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure deterministic PT-BR generator for Ticker Detail qualitative blocks (Favor, Attention, Risk).
 * 100% grounded in real BigDecimal values — zero invented numbers, strictly non-advisory (Gate G8).
 */
public final class DeterministicQualitativeGenerator {

    public record QualitativeBlocks(
        List<String> favorPoints,
        List<String> attentionPoints,
        List<String> riskPoints,
        String nonAdvisoryDisclaimer
    ) {
    }

    public QualitativeBlocks generate(StockInstrument instrument, StockQuoteSnapshot quote) {
        List<String> favor = new ArrayList<>();
        List<String> attention = new ArrayList<>();
        List<String> risk = new ArrayList<>();

        String ticker = instrument.ticker();
        String priceText = formatUsd(quote.priceUsd());

        if (quote.dailyChangePct().compareTo(BigDecimal.ZERO) > 0) {
            favor.add(String.format(
                "%s negocia a %s com variação positiva de +%s%% no pregão mais recente.",
                ticker, priceText, formatPct(quote.dailyChangePct())
            ));
        }
        if (quote.change12mPct() != null && quote.change12mPct().compareTo(BigDecimal.ZERO) > 0) {
            favor.add(String.format(
                "Desempenho acumulado em 12 meses de +%s%% no setor de %s.",
                formatPct(quote.change12mPct()), instrument.sectorNamePt()
            ));
        }
        if (quote.roePct() != null && quote.roePct().compareTo(new BigDecimal("10")) >= 0) {
            favor.add(String.format(
                "Retorno sobre patrimônio líquido (ROE) reportado em %s%% com base nos demonstrativos recentes.",
                formatPct(quote.roePct())
            ));
        }
        if (favor.size() < 2) {
            favor.add(String.format(
                "Ação listada na %s (%s) com acompanhamento contínuo de preço (%s) e indicadores públicos.",
                instrument.exchange(), instrument.sectorNamePt(), priceText
            ));
        }
        if (favor.size() < 2 && quote.dollarVolumeUsd().compareTo(BigDecimal.ZERO) > 0) {
            favor.add(String.format(
                "Classificação de liquidez %s com negociação acompanhada em USD.",
                quote.liquidityTier().name()
            ));
        }

        // Attention points
        if (quote.rsi14() != null) {
            String zone = quote.rsi14().compareTo(new BigDecimal("70")) >= 0 ? "região elevada (>= 70)"
                : quote.rsi14().compareTo(new BigDecimal("30")) <= 0 ? "região pressionada (<= 30)"
                : "faixa intermediária";
            attention.add(String.format(
                "RSI-14 calculado localmente em %s (%s).",
                formatPct(quote.rsi14()), zone
            ));
        }
        if (quote.distanceFromHighPct() != null) {
            attention.add(String.format(
                "Cotação atual a %s%% da máxima de 52 semanas.",
                formatPct(quote.distanceFromHighPct())
            ));
        }
        if (quote.daysToNextEarnings() != null) {
            attention.add(String.format(
                "Próxima divulgação de balanço prevista em %d dia(s) corrido(s).",
                quote.daysToNextEarnings()
            ));
        }
        if (attention.size() < 2) {
            attention.add(String.format(
                "Múltiplo P/L atual: %s; acompanhe atualizações trimestrais junto à SEC EDGAR.",
                quote.peRatio() != null ? formatPct(quote.peRatio()) + "x" : "indisponível/não aplicável (—)"
            ));
        }

        // Risk points
        if (quote.peRatio() == null) {
            risk.add("P/L não aplicável (—) por ausência de lucro líquido positivo no período TTM apurado.");
        } else if (quote.peRatio().compareTo(new BigDecimal("40")) > 0) {
            risk.add(String.format(
                "Múltiplo P/L elevado (%sx) pode amplificar sensibilidade a revisões de lucro e taxas de juros dos EUA.",
                formatPct(quote.peRatio())
            ));
        }
        if (quote.oscillation1yPct() != null && quote.oscillation1yPct().compareTo(new BigDecimal("40")) > 0) {
            risk.add(String.format(
                "Oscilação de 52 semanas de %s%% indica volatilidade relevante no período observado.",
                formatPct(quote.oscillation1yPct())
            ));
        }
        if (quote.shortInterestPct() != null && quote.shortInterestPct().compareTo(new BigDecimal("5")) >= 0) {
            risk.add(String.format(
                "Posição vendida (Short Interest) reportada em %s%% do float.",
                formatPct(quote.shortInterestPct())
            ));
        }
        if (quote.lowLiquidityWarning()) {
            risk.add("Ativo sinalizado com alerta de menor liquidez / porte reduzido (small cap).");
        }
        if (risk.size() < 2) {
            risk.add("Risco de mercado inerente à renda variável americana, incluindo variações cambiais em USD e eventos macroeconômicos dos EUA.");
        }
        if (risk.size() < 2) {
            risk.add("Resultados trimestrais podem gerar reações de preço contrárias à surpresa de lucro por ação.");
        }

        return new QualitativeBlocks(
            List.copyOf(favor.subList(0, Math.min(4, favor.size()))),
            List.copyOf(attention.subList(0, Math.min(4, attention.size()))),
            List.copyOf(risk.subList(0, Math.min(4, risk.size()))),
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT
        );
    }

    private String formatUsd(BigDecimal val) {
        return "US$ " + val.setScale(2, RoundingMode.HALF_EVEN).toPlainString().replace('.', ',');
    }

    private String formatPct(BigDecimal val) {
        return val.setScale(2, RoundingMode.HALF_EVEN).toPlainString().replace('.', ',');
    }
}
