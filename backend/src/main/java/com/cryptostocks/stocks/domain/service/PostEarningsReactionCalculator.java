package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReactionReferenceType;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReleaseSession;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Map;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;

/**
 * Pure domain service computing earnings surprises and post-earnings real price reaction independently
 * (preserving inverse reactions, e.g. positive EPS surprise with negative price reaction, FR-015 / SC-004).
 */
public final class PostEarningsReactionCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record ReactionOutcome(
        LocalDate preReleaseDate,
        LocalDate postReleaseDate,
        BigDecimal priceReactionPct,
        ReactionReferenceType referenceType
    ) {
    }

    public BigDecimal computeSurprisePct(BigDecimal actual, BigDecimal estimate) {
        if (actual == null || estimate == null || estimate.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return actual.subtract(estimate)
            .divide(estimate.abs(), StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);
    }

    public ReactionOutcome computePriceReaction(
        LocalDate reportDate,
        ReleaseSession session,
        BigDecimal preReleaseCloseUsd,
        BigDecimal postReleasePriceUsd,
        boolean postSessionClosed,
        UsMarketCalendar calendar,
        Map<LocalDate, UsMarketHoliday> holidays
    ) {
        LocalDate preDate;
        LocalDate postDate;
        if (session == ReleaseSession.AMC) {
            preDate = reportDate;
            postDate = calendar.nextTradingDay(reportDate, holidays);
        } else {
            // BMO, DMT, or TBD default to prior trading close vs report date session
            preDate = calendar.previousTradingDay(reportDate, holidays);
            postDate = reportDate;
        }

        if (preReleaseCloseUsd == null || postReleasePriceUsd == null
            || preReleaseCloseUsd.compareTo(BigDecimal.ZERO) <= 0
            || postReleasePriceUsd.compareTo(BigDecimal.ZERO) <= 0) {
            return new ReactionOutcome(preDate, postDate, null, ReactionReferenceType.PENDING);
        }

        BigDecimal reactionPct = postReleasePriceUsd.subtract(preReleaseCloseUsd)
            .divide(preReleaseCloseUsd, StocksConstants.DECIMAL_MC)
            .multiply(HUNDRED, StocksConstants.DECIMAL_MC)
            .setScale(4, RoundingMode.HALF_EVEN);

        ReactionReferenceType refType = postSessionClosed
            ? ReactionReferenceType.CLOSE_TO_CLOSE
            : ReactionReferenceType.INTRADAY_LATEST;

        return new ReactionOutcome(preDate, postDate, reactionPct, refType);
    }
}
