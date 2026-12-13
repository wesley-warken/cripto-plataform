package com.cryptostocks.radar.domain.service;

import com.cryptostocks.radar.domain.enums.SignedDirection;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure BigDecimal Attention Volume detector (FR-020):
 * Requires >= 12 daily bars (close_{t-11}..close_t -> 10 prior daily absolute changes + today's change).
 * Triggers when avg10dAbsChangePct > 0 and |dailySignedChangePct| / avg10dAbsChangePct >= 2.0000.
 */
public final class AttentionVolumeCalculator {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TEN = new BigDecimal("10");
    private static final BigDecimal TRIGGER_RATIO = new BigDecimal("2.0000");
    private static final int MIN_DAILY_BARS = 12;

    public AttentionVolumeResult calculate(List<BigDecimal> dailyClosesAsc) {
        if (dailyClosesAsc == null || dailyClosesAsc.size() < MIN_DAILY_BARS) {
            return AttentionVolumeResult.empty();
        }
        int n = dailyClosesAsc.size();
        BigDecimal currentClose = dailyClosesAsc.get(n - 1);
        BigDecimal prevClose = dailyClosesAsc.get(n - 2);
        if (currentClose == null || prevClose == null || prevClose.signum() <= 0) {
            return AttentionVolumeResult.empty();
        }

        BigDecimal dailySignedPct = currentClose.subtract(prevClose, MC)
            .divide(prevClose, MC)
            .multiply(HUNDRED, MC)
            .setScale(4, RoundingMode.HALF_EVEN);
        BigDecimal dailyAbsPct = dailySignedPct.abs().setScale(4, RoundingMode.HALF_EVEN);

        BigDecimal sumAbs = BigDecimal.ZERO;
        for (int i = n - 11; i <= n - 2; i++) {
            BigDecimal closeI = dailyClosesAsc.get(i);
            BigDecimal closePrev = dailyClosesAsc.get(i - 1);
            if (closeI == null || closePrev == null || closePrev.signum() <= 0) {
                return AttentionVolumeResult.empty();
            }
            BigDecimal pct = closeI.subtract(closePrev, MC)
                .divide(closePrev, MC)
                .multiply(HUNDRED, MC)
                .abs();
            sumAbs = sumAbs.add(pct, MC);
        }

        BigDecimal avg10d = sumAbs.divide(TEN, MC).setScale(4, RoundingMode.HALF_EVEN);
        SignedDirection direction = dailySignedPct.signum() >= 0
            ? SignedDirection.POSITIVO
            : SignedDirection.NEGATIVO;

        if (avg10d.signum() <= 0) {
            return new AttentionVolumeResult(dailySignedPct, dailyAbsPct, avg10d, null, false, direction);
        }

        BigDecimal ratio = dailyAbsPct.divide(avg10d, MC).setScale(4, RoundingMode.HALF_EVEN);
        boolean triggered = ratio.compareTo(TRIGGER_RATIO) >= 0;

        return new AttentionVolumeResult(dailySignedPct, dailyAbsPct, avg10d, ratio, triggered, direction);
    }

    public record AttentionVolumeResult(
        BigDecimal dailySignedChangePct,
        BigDecimal dailyAbsChangePct,
        BigDecimal avg10dAbsChangePct,
        BigDecimal ratio,
        boolean triggered,
        SignedDirection direction
    ) {
        public static AttentionVolumeResult empty() {
            return new AttentionVolumeResult(null, null, null, null, false, null);
        }
    }
}
