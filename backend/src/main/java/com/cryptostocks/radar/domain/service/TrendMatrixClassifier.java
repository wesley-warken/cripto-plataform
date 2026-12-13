package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import java.math.BigDecimal;

/**
 * Multi-horizon deterministic trend classifier (FR-014, FR-015) and transition composer:
 * Score in [-4, +4] mapped to ALTA_FORTE (>= +3), ALTA (+1..+2), NEUTRA (0), BAIXA (-2..-1), BAIXA_FORTE (<= -3).
 * Preserves divergences across horizons without artificial smoothing.
 */
public final class TrendMatrixClassifier {

    private static final BigDecimal RSI_BULL = new BigDecimal("55");
    private static final BigDecimal RSI_BEAR = new BigDecimal("45");

    public TrendLevel classify1h(
        RelativePosition ema9Vs261h,
        RelativePosition ema12Vs501h,
        SupertrendDirection supertrend1h,
        BigDecimal rsi1h
    ) {
        if (ema9Vs261h == null && ema12Vs501h == null && supertrend1h == null && rsi1h == null) {
            return null;
        }
        int score = scorePosition(ema9Vs261h)
            + scorePosition(ema12Vs501h)
            + scoreSupertrend(supertrend1h)
            + scoreRsi(rsi1h);
        return TrendLevel.fromScore(score);
    }

    public TrendLevel classifyShortTerm(
        RelativePosition ema9Vs264h,
        RelativePosition ema12Vs504h,
        SupertrendDirection supertrend4h,
        BigDecimal rsi4h
    ) {
        if (ema9Vs264h == null && ema12Vs504h == null && supertrend4h == null && rsi4h == null) {
            return null;
        }
        int score = scorePosition(ema9Vs264h)
            + scorePosition(ema12Vs504h)
            + scoreSupertrend(supertrend4h)
            + scoreRsi(rsi4h);
        return TrendLevel.fromScore(score);
    }

    public TrendLevel classifyMediumTerm(
        RelativePosition ema12Vs501d,
        SupertrendDirection supertrend1d,
        SignedDirection macdStatus,
        BigDecimal rsi1d
    ) {
        if (ema12Vs501d == null && supertrend1d == null && macdStatus == null && rsi1d == null) {
            return null;
        }
        int score = scorePosition(ema12Vs501d)
            + scoreSupertrend(supertrend1d)
            + scoreSigned(macdStatus)
            + scoreRsi(rsi1d);
        return TrendLevel.fromScore(score);
    }

    public TrendLevel classifyLongTerm(
        RelativePosition ema9Vs1001d,
        SupertrendDirection supertrend1w,
        BigDecimal rsi1w,
        BigDecimal perf3m
    ) {
        if (ema9Vs1001d == null && supertrend1w == null && rsi1w == null && perf3m == null) {
            return null;
        }
        int score = scorePosition(ema9Vs1001d)
            + scoreSupertrend(supertrend1w)
            + scoreRsi(rsi1w)
            + scoreReturn(perf3m);
        return TrendLevel.fromScore(score);
    }

    public String composeTransitionCode(TrendLevel previous, TrendLevel current) {
        if (current == null) {
            return null;
        }
        if (previous == null || previous == current) {
            return "STABLE_" + current.name();
        }
        return previous.name() + "_TO_" + current.name();
    }

    public static String formatTransitionLabelPtBr(String transitionCode) {
        if (transitionCode == null || transitionCode.isBlank()) {
            return null;
        }
        if (transitionCode.startsWith("STABLE_")) {
            String state = transitionCode.substring("STABLE_".length());
            TrendLevel level = parseTrendOrNull(state);
            return level != null ? "Estável (" + level.labelPtBr() + ")" : transitionCode;
        }
        int idx = transitionCode.indexOf("_TO_");
        if (idx > 0) {
            TrendLevel prev = parseTrendOrNull(transitionCode.substring(0, idx));
            TrendLevel curr = parseTrendOrNull(transitionCode.substring(idx + 4));
            if (prev != null && curr != null) {
                return prev.labelPtBr() + " -> " + curr.labelPtBr();
            }
        }
        return transitionCode;
    }

    private static TrendLevel parseTrendOrNull(String raw) {
        try {
            return TrendLevel.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private int scorePosition(RelativePosition pos) {
        if (pos == null) {
            return 0;
        }
        return pos == RelativePosition.ACIMA ? 1 : -1;
    }

    private int scoreSupertrend(SupertrendDirection dir) {
        if (dir == null) {
            return 0;
        }
        return dir == SupertrendDirection.ALTA ? 1 : -1;
    }

    private int scoreSigned(SignedDirection dir) {
        if (dir == null) {
            return 0;
        }
        return dir == SignedDirection.POSITIVO ? 1 : -1;
    }

    private int scoreRsi(BigDecimal rsi) {
        if (rsi == null) {
            return 0;
        }
        if (rsi.compareTo(RSI_BULL) > 0) {
            return 1;
        }
        if (rsi.compareTo(RSI_BEAR) < 0) {
            return -1;
        }
        return 0;
    }

    private int scoreReturn(BigDecimal perf3m) {
        if (perf3m == null) {
            return 0;
        }
        int cmp = perf3m.signum();
        return Integer.compare(cmp, 0);
    }
}
