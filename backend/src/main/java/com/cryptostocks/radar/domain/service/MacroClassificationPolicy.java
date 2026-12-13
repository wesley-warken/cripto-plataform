package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.TrendLevel;
import java.math.BigDecimal;

/**
 * Deterministic classifier for the 4 persistent Macro Header indicators (FR-001, FR-002):
 * - BTC Fear & Greed (0..100): 0-24 MEDO_EXTREMO, 25-44 MEDO, 45-54 NEUTRO, 55-74 GANANCIA, 75-100 GANANCIA_EXTREMA
 * - USD (DXY) & Gold (XAU/PAXG) 5-level trend via EMA 9/21/50 + RSI-14.
 */
public final class MacroClassificationPolicy {

    private static final BigDecimal FG_FEAR = new BigDecimal("25");
    private static final BigDecimal FG_NEUTRAL = new BigDecimal("45");
    private static final BigDecimal FG_GREED = new BigDecimal("55");
    private static final BigDecimal FG_EXTREME_GREED = new BigDecimal("75");
    private static final BigDecimal RSI_BULL = new BigDecimal("55");
    private static final BigDecimal RSI_BEAR = new BigDecimal("45");

    public String classifyFearAndGreed(BigDecimal indexValue) {
        if (indexValue == null) {
            return null;
        }
        if (indexValue.compareTo(FG_FEAR) < 0) {
            return "MEDO_EXTREMO";
        }
        if (indexValue.compareTo(FG_NEUTRAL) < 0) {
            return "MEDO";
        }
        if (indexValue.compareTo(FG_GREED) < 0) {
            return "NEUTRO";
        }
        if (indexValue.compareTo(FG_EXTREME_GREED) < 0) {
            return "GANANCIA";
        }
        return "GANANCIA_EXTREMA";
    }

    public TrendLevel classifyMacroTrend(
        BigDecimal price,
        BigDecimal ema9,
        BigDecimal ema21,
        BigDecimal ema50,
        BigDecimal rsi14
    ) {
        int score = 0;
        if (price != null && ema9 != null) {
            score += price.compareTo(ema9) >= 0 ? 1 : -1;
        }
        if (ema9 != null && ema21 != null) {
            score += ema9.compareTo(ema21) >= 0 ? 1 : -1;
        }
        if (ema21 != null && ema50 != null) {
            score += ema21.compareTo(ema50) >= 0 ? 1 : -1;
        }
        if (rsi14 != null) {
            if (rsi14.compareTo(RSI_BULL) > 0) {
                score += 1;
            } else if (rsi14.compareTo(RSI_BEAR) < 0) {
                score -= 1;
            }
        }
        return TrendLevel.fromScore(score);
    }
}
