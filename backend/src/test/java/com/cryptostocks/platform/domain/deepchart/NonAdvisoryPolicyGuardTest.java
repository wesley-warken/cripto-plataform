package com.cryptostocks.platform.domain.deepchart;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.platform.domain.deepchart.ChartReading.ConfidenceLabel;
import com.cryptostocks.platform.domain.deepchart.ChartReading.ObservedPattern;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PredominantTrend;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PriceRegion;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NonAdvisoryPolicyGuardTest {

    private final NonAdvisoryPolicyGuard guard = new NonAdvisoryPolicyGuard();

    @Test
    @DisplayName("Neutralizes prescriptive buy/sell and guaranteed-target phrases in PT-BR and EN")
    void shouldNeutralizePrescriptiveLanguage() {
        String rawPtBr = "Compre agora em rompimento com alvo garantido e lucro garantido, ou venda imediatamente se perder suporte.";
        assertThat(guard.containsPrescriptiveLanguage(rawPtBr)).isTrue();

        String sanitizedPtBr = guard.sanitizeText(rawPtBr);
        assertThat(sanitizedPtBr.toLowerCase())
            .doesNotContain("compre agora", "alvo garantido", "lucro garantido", "venda imediatamente");
        assertThat(guard.containsPrescriptiveLanguage(sanitizedPtBr)).isFalse();

        String rawEn = "Strong buy signal! Buy now for guaranteed profit or sell now on breakdown.";
        assertThat(guard.containsPrescriptiveLanguage(rawEn)).isTrue();

        String sanitizedEn = guard.sanitizeText(rawEn);
        assertThat(sanitizedEn.toLowerCase())
            .doesNotContain("strong buy", "buy now", "guaranteed profit", "sell now");
        assertThat(guard.containsPrescriptiveLanguage(sanitizedEn)).isFalse();
    }

    @Test
    @DisplayName("Preserves neutral descriptive technical language intact")
    void shouldPreserveNeutralTechnicalObservations() {
        String neutral = "Estrutura de topos e fundos ascendentes com consolidação próxima à região de 92000.00.";
        assertThat(guard.containsPrescriptiveLanguage(neutral)).isFalse();
        assertThat(guard.sanitizeText(neutral)).isEqualTo(neutral);
    }

    @Test
    @DisplayName("Always enforces mandatory non-advisory disclaimer even when blank or tampered")
    void shouldAlwaysEnforceMandatoryDisclaimer() {
        assertThat(guard.ensureDisclaimer(null))
            .isEqualTo(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR);
        assertThat(guard.ensureDisclaimer("   "))
            .isEqualTo(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR);
        assertThat(guard.ensureDisclaimer("Recomendação de compra garantida."))
            .isEqualTo(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR);
        assertThat(guard.ensureDisclaimer("Apenas um texto qualquer sem aviso legal."))
            .isEqualTo(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR);
        assertThat(guard.ensureDisclaimer(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR))
            .isEqualTo(NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR);
    }

    @Test
    @DisplayName("Sanitizes full ChartReading and enforces empty BigDecimal regions when price scale is absent")
    void shouldSanitizeChartReadingAndEnforceEmptyRegionsWithoutPriceScale() {
        ChartReading rawFull = new ChartReading(
            "BTC/USD",
            "1D",
            true,
            PredominantTrend.BULLISH,
            List.of(new ObservedPattern("Triângulo Ascendente", "Sinal de compra claro, compre agora.", ConfidenceLabel.ALTA)),
            List.of(new PriceRegion(new BigDecimal("88000.50"), new BigDecimal("89500.00"), "Hora de comprar no suporte")),
            List.of(new PriceRegion(new BigDecimal("96000.00"), new BigDecimal("98000.00"), "Venda forte na resistência")),
            "Recomendamos comprar com retorno garantido no rompimento.",
            null
        );

        ChartReading cleanFull = guard.sanitizeReading(rawFull);
        assertThat(cleanFull.observedPatterns().getFirst().description().toLowerCase())
            .doesNotContain("sinal de compra", "compre agora");
        assertThat(cleanFull.supportRegions().getFirst().priceLow()).isEqualByComparingTo("88000.50");
        assertThat(cleanFull.supportRegions().getFirst().note().toLowerCase()).doesNotContain("hora de comprar");
        assertThat(cleanFull.resistanceRegions().getFirst().note().toLowerCase()).doesNotContain("venda forte");
        assertThat(cleanFull.technicalSummary().toLowerCase())
            .doesNotContain("recomendamos comprar", "retorno garantido");

        // When priceScaleDetected is false, ChartReading MUST strip all numeric support/resistance regions
        ChartReading partialWithoutScale = new ChartReading(
            "ETH",
            "4H",
            false,
            PredominantTrend.SIDEWAYS,
            List.of(new ObservedPattern("Consolidação", "Faixa lateral observada", ConfidenceLabel.MEDIA)),
            List.of(new PriceRegion(new BigDecimal("3000"), new BigDecimal("3100"), "Inventado")),
            List.of(new PriceRegion(new BigDecimal("3500"), new BigDecimal("3600"), "Inventado")),
            "Estrutura lateral visível sem escala.",
            "Eixo numérico ausente."
        );
        assertThat(partialWithoutScale.priceScaleDetected()).isFalse();
        assertThat(partialWithoutScale.supportRegions()).isEmpty();
        assertThat(partialWithoutScale.resistanceRegions()).isEmpty();
    }
}
