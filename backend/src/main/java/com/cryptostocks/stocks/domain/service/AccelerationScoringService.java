package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.AccelerationScore.ComponentBreakdown;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Pure deterministic BigDecimal Acceleration scoring engine (0..100) and informational stage classifier.
 * 5 transparent sub-scores:
 * 1. Momentum (0-30)
 * 2. RSI-14 technical zone (0-20)
 * 3. Proximity to 52w high (0-20)
 * 4. Directional relative volume (0-15) — NEVER awards > 5 pts on a negative day
 * 5. Fundamental & earnings catalyst (0-15)
 */
public final class AccelerationScoringService {

    public static final int MINIMUM_SHOWCASE_SCORE = 55;

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record AccelerationInput(
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        BigDecimal change1mPct,
        BigDecimal change12mPct,
        BigDecimal sma20Usd,
        BigDecimal sma50Usd,
        BigDecimal rsi14,
        BigDecimal distanceFromHighPct,
        BigDecimal dailyVolume,
        BigDecimal avgVolume30d,
        BigDecimal lastEpsSurprisePct,
        BigDecimal lastPriceReactionPct,
        BigDecimal roePct
    ) {
    }

    public AccelerationScore evaluate(AccelerationInput in) {
        int momentumPts = scoreMomentum(in);
        int rsiPts = scoreRsi(in.rsi14());
        int highProxPts = scoreHighProximity(in.distanceFromHighPct());
        BigDecimal relVol = computeRelativeVolume(in.dailyVolume(), in.avgVolume30d());
        int volPts = scoreDirectionalVolume(relVol, in.dailyChangePct());
        int catalystPts = scoreCatalyst(in.lastEpsSurprisePct(), in.lastPriceReactionPct(), in.roePct());

        int total = Math.max(0, Math.min(100, momentumPts + rsiPts + highProxPts + volPts + catalystPts));
        ComponentBreakdown breakdown = new ComponentBreakdown(momentumPts, rsiPts, highProxPts, volPts, catalystPts);
        AccelerationStage stage = classifyStage(total, in, relVol);

        return new AccelerationScore(
            total,
            stage,
            stage.color(),
            stage.labelPt(),
            breakdown,
            relVol
        );
    }

    public Optional<AccelerationScore> evaluateForShowcase(AccelerationInput in) {
        AccelerationScore result = evaluate(in);
        return result.score() >= MINIMUM_SHOWCASE_SCORE ? Optional.of(result) : Optional.empty();
    }

    private int scoreMomentum(AccelerationInput in) {
        int pts = 0;
        if (in.change12mPct() != null) {
            if (in.change12mPct().compareTo(new BigDecimal("40")) >= 0) {
                pts += 12;
            } else if (in.change12mPct().compareTo(new BigDecimal("20")) >= 0) {
                pts += 9;
            } else if (in.change12mPct().compareTo(new BigDecimal("5")) >= 0) {
                pts += 5;
            } else if (in.change12mPct().compareTo(BigDecimal.ZERO) > 0) {
                pts += 2;
            }
        }
        if (in.change1mPct() != null) {
            if (in.change1mPct().compareTo(new BigDecimal("10")) >= 0) {
                pts += 8;
            } else if (in.change1mPct().compareTo(new BigDecimal("3")) >= 0) {
                pts += 5;
            } else if (in.change1mPct().compareTo(BigDecimal.ZERO) > 0) {
                pts += 2;
            }
        }
        if (in.priceUsd() != null && in.sma20Usd() != null && in.priceUsd().compareTo(in.sma20Usd()) > 0) {
            pts += 5;
        }
        if (in.priceUsd() != null && in.sma50Usd() != null && in.priceUsd().compareTo(in.sma50Usd()) > 0) {
            pts += 5;
        }
        return Math.min(30, pts);
    }

    private int scoreRsi(BigDecimal rsi14) {
        if (rsi14 == null) {
            return 6;
        }
        if (rsi14.compareTo(new BigDecimal("52")) >= 0 && rsi14.compareTo(new BigDecimal("68")) <= 0) {
            return 20;
        }
        if ((rsi14.compareTo(new BigDecimal("45")) >= 0 && rsi14.compareTo(new BigDecimal("52")) < 0)
            || (rsi14.compareTo(new BigDecimal("68")) > 0 && rsi14.compareTo(new BigDecimal("75")) <= 0)) {
            return 14;
        }
        if (rsi14.compareTo(new BigDecimal("75")) > 0 && rsi14.compareTo(new BigDecimal("80")) <= 0) {
            return 9;
        }
        if (rsi14.compareTo(new BigDecimal("80")) > 0) {
            return 6;
        }
        if (rsi14.compareTo(new BigDecimal("40")) >= 0) {
            return 7;
        }
        return 3;
    }

    private int scoreHighProximity(BigDecimal distanceFromHighPct) {
        if (distanceFromHighPct == null) {
            return 4;
        }
        if (distanceFromHighPct.compareTo(new BigDecimal("-5")) >= 0) {
            return 20;
        }
        if (distanceFromHighPct.compareTo(new BigDecimal("-15")) >= 0) {
            return 14;
        }
        if (distanceFromHighPct.compareTo(new BigDecimal("-25")) >= 0) {
            return 8;
        }
        return 3;
    }

    private BigDecimal computeRelativeVolume(BigDecimal dailyVolume, BigDecimal avgVolume30d) {
        if (dailyVolume == null || avgVolume30d == null || avgVolume30d.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return dailyVolume.divide(avgVolume30d, StocksConstants.DECIMAL_MC).setScale(4, RoundingMode.HALF_EVEN);
    }

    private int scoreDirectionalVolume(BigDecimal relVol, BigDecimal dailyChangePct) {
        if (relVol == null || dailyChangePct == null) {
            return 3;
        }
        // Strictly never award > 5 pts on a negative price day (distribution volume is not bullish acceleration)
        if (dailyChangePct.compareTo(BigDecimal.ZERO) < 0) {
            return relVol.compareTo(BigDecimal.ONE) >= 0 ? 3 : 5;
        }
        if (relVol.compareTo(new BigDecimal("1.50")) >= 0) {
            return 15;
        }
        if (relVol.compareTo(new BigDecimal("1.25")) >= 0) {
            return 12;
        }
        if (relVol.compareTo(BigDecimal.ONE) >= 0) {
            return 8;
        }
        return 5;
    }

    private int scoreCatalyst(BigDecimal epsSurprisePct, BigDecimal priceReactionPct, BigDecimal roePct) {
        int pts = 0;
        if (epsSurprisePct != null && epsSurprisePct.compareTo(BigDecimal.ZERO) > 0) {
            pts += 6;
        }
        if (priceReactionPct != null && priceReactionPct.compareTo(BigDecimal.ZERO) > 0) {
            pts += 5;
        }
        if (roePct != null && roePct.compareTo(BigDecimal.ZERO) > 0) {
            pts += 4;
        }
        return Math.min(15, pts);
    }

    private AccelerationStage classifyStage(int score, AccelerationInput in, BigDecimal relVol) {
        BigDecimal distAboveSma20 = computePctAboveSma20(in.priceUsd(), in.sma20Usd());
        boolean rsiOverheated = in.rsi14() != null && in.rsi14().compareTo(new BigDecimal("70")) >= 0;
        boolean extendedAboveSma20 = distAboveSma20 != null && distAboveSma20.compareTo(new BigDecimal("12")) > 0;

        if (score >= 65 && (rsiOverheated || extendedAboveSma20)) {
            return AccelerationStage.HEATED_YELLOW;
        }
        boolean nearHigh = in.distanceFromHighPct() != null
            && in.distanceFromHighPct().compareTo(new BigDecimal("-5")) >= 0;
        boolean strongPositiveVol = relVol != null && relVol.compareTo(new BigDecimal("1.25")) >= 0
            && in.dailyChangePct() != null && in.dailyChangePct().compareTo(BigDecimal.ZERO) >= 0;
        if (score >= 75 && !rsiOverheated && nearHigh && strongPositiveVol) {
            return AccelerationStage.BREAKOUT_ADVANCED;
        }
        return AccelerationStage.EARLY_GREEN;
    }

    private BigDecimal computePctAboveSma20(BigDecimal priceUsd, BigDecimal sma20Usd) {
        if (priceUsd == null || sma20Usd == null || sma20Usd.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return priceUsd.subtract(sma20Usd)
            .divide(sma20Usd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }
}
