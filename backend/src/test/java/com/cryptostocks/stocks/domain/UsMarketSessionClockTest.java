package com.cryptostocks.stocks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cryptostocks.stocks.domain.model.ComparisonSet;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksDomainException.StocksErrorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.HolidayClosureType;
import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReactionReferenceType;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReleaseSession;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import com.cryptostocks.stocks.domain.service.FundamentalMetricEvaluator;
import com.cryptostocks.stocks.domain.service.LiquidityClassifier;
import com.cryptostocks.stocks.domain.service.PostEarningsReactionCalculator;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar.SessionEvaluation;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UsMarketSessionClockTest {

    private final UsMarketCalendar calendar = new UsMarketCalendar();
    private final Map<LocalDate, UsMarketHoliday> holidays2026 = Map.of(
        LocalDate.of(2026, 11, 26),
        new UsMarketHoliday(LocalDate.of(2026, 11, 26), "Thanksgiving Day", HolidayClosureType.FULL_CLOSE),
        LocalDate.of(2026, 11, 27),
        new UsMarketHoliday(LocalDate.of(2026, 11, 27), "Day After Thanksgiving (Early Close 13:00 ET)", HolidayClosureType.EARLY_CLOSE_1300)
    );

    @Test
    @DisplayName("Regular weekday resolves PRE_MARKET, OPEN, AFTER_HOURS, and CLOSED in America/New_York")
    void shouldResolveRegularWeekdaySessionStates() {
        LocalDate wednesday = LocalDate.of(2026, 11, 25);

        Instant preMarketUtc = ZonedDateTime.of(wednesday, LocalTime.of(8, 0), StocksConstants.NY_ZONE).toInstant();
        Instant openUtc = ZonedDateTime.of(wednesday, LocalTime.of(10, 30), StocksConstants.NY_ZONE).toInstant();
        Instant afterHoursUtc = ZonedDateTime.of(wednesday, LocalTime.of(17, 0), StocksConstants.NY_ZONE).toInstant();
        Instant closedUtc = ZonedDateTime.of(wednesday, LocalTime.of(21, 0), StocksConstants.NY_ZONE).toInstant();

        assertThat(calendar.evaluate(preMarketUtc, holidays2026).sessionState()).isEqualTo(MarketSessionState.PRE_MARKET);
        SessionEvaluation openEval = calendar.evaluate(openUtc, holidays2026);
        assertThat(openEval.tradingDay()).isTrue();
        assertThat(openEval.sessionState()).isEqualTo(MarketSessionState.OPEN);
        assertThat(openEval.currentSessionOpenUtc()).isNotNull();
        assertThat(openEval.currentSessionCloseUtc()).isNotNull();

        assertThat(calendar.evaluate(afterHoursUtc, holidays2026).sessionState()).isEqualTo(MarketSessionState.AFTER_HOURS);
        assertThat(calendar.evaluate(closedUtc, holidays2026).sessionState()).isEqualTo(MarketSessionState.CLOSED);
    }

    @Test
    @DisplayName("FULL_CLOSE holiday and weekend resolve CLOSED with tradingDay=false and null current session bounds")
    void shouldResolveHolidayAndWeekendClosed() {
        Instant thanksgiving = ZonedDateTime.of(LocalDate.of(2026, 11, 26), LocalTime.of(11, 0), StocksConstants.NY_ZONE).toInstant();
        SessionEvaluation holidayEval = calendar.evaluate(thanksgiving, holidays2026);
        assertThat(holidayEval.tradingDay()).isFalse();
        assertThat(holidayEval.sessionState()).isEqualTo(MarketSessionState.CLOSED);
        assertThat(holidayEval.holidayName()).isEqualTo("Thanksgiving Day");
        assertThat(holidayEval.currentSessionOpenUtc()).isNull();
        assertThat(holidayEval.currentSessionCloseUtc()).isNull();
        assertThat(holidayEval.previousCompletedTradingDate()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(holidayEval.nextTradingDate()).isEqualTo(LocalDate.of(2026, 11, 27));

        Instant saturday = ZonedDateTime.of(LocalDate.of(2026, 11, 28), LocalTime.of(12, 0), StocksConstants.NY_ZONE).toInstant();
        SessionEvaluation weekendEval = calendar.evaluate(saturday, holidays2026);
        assertThat(weekendEval.tradingDay()).isFalse();
        assertThat(weekendEval.sessionState()).isEqualTo(MarketSessionState.CLOSED);
        assertThat(weekendEval.nextTradingDate()).isEqualTo(LocalDate.of(2026, 11, 30));
    }

    @Test
    @DisplayName("EARLY_CLOSE_1300 closes regular session at 13:00 ET (12:55 OPEN, 13:05 AFTER_HOURS)")
    void shouldRespectEarlyClose1300Et() {
        LocalDate blackFriday = LocalDate.of(2026, 11, 27);
        Instant beforeEarlyClose = ZonedDateTime.of(blackFriday, LocalTime.of(12, 55), StocksConstants.NY_ZONE).toInstant();
        Instant afterEarlyClose = ZonedDateTime.of(blackFriday, LocalTime.of(13, 5), StocksConstants.NY_ZONE).toInstant();

        assertThat(calendar.evaluate(beforeEarlyClose, holidays2026).sessionState()).isEqualTo(MarketSessionState.OPEN);
        assertThat(calendar.evaluate(afterEarlyClose, holidays2026).sessionState()).isEqualTo(MarketSessionState.AFTER_HOURS);
        assertThat(calendar.isAtOrAfterCloseReportTime(
            ZonedDateTime.of(blackFriday, LocalTime.of(13, 15), StocksConstants.NY_ZONE).toInstant(),
            holidays2026
        )).isTrue();
    }

    @Test
    @DisplayName("ComparisonSet enforces 1..3 distinct uppercase tickers and rejects 4th or duplicate with 422 codes")
    void shouldValidateComparisonSetLimitsAndDuplicates() {
        ComparisonSet valid = ComparisonSet.of(List.of("aapl, msft", "GOOGL"));
        assertThat(valid.tickers()).containsExactly("AAPL", "MSFT", "GOOGL");

        assertThatThrownBy(() -> ComparisonSet.of(List.of("AAPL", "MSFT", "GOOGL", "NVDA")))
            .isInstanceOf(StocksDomainException.class)
            .satisfies(ex -> {
                StocksDomainException sde = (StocksDomainException) ex;
                assertThat(sde.httpStatus()).isEqualTo(422);
                assertThat(sde.errorCode()).isEqualTo(StocksErrorCode.COMPARE_LIMIT_EXCEEDED);
            });

        assertThatThrownBy(() -> ComparisonSet.of(List.of("AAPL", "aapl")))
            .isInstanceOf(StocksDomainException.class)
            .satisfies(ex -> {
                StocksDomainException sde = (StocksDomainException) ex;
                assertThat(sde.httpStatus()).isEqualTo(422);
                assertThat(sde.errorCode()).isEqualTo(StocksErrorCode.DUPLICATE_TICKER_IN_COMPARE);
            });
    }

    @Test
    @DisplayName("LiquidityClassifier and FundamentalMetricEvaluator handle small-cap warnings and null P/L & ROE")
    void shouldClassifyLiquidityAndHandleNullFundamentals() {
        LiquidityClassifier liquidity = new LiquidityClassifier();
        assertThat(liquidity.classifyTier(new BigDecimal("350000000000"))).isEqualTo(LiquidityTier.MEGA);
        assertThat(liquidity.classifyTier(new BigDecimal("900000000"))).isEqualTo(LiquidityTier.SMALL);
        assertThat(liquidity.isLowLiquidityWarning(new BigDecimal("900000000"), new BigDecimal("5000000"))).isTrue();
        assertThat(liquidity.classifyDirection(new BigDecimal("-2.45"))).isEqualTo(PriceDirection.DOWN);

        FundamentalMetricEvaluator eval = new FundamentalMetricEvaluator();
        assertThat(eval.computePeRatio(new BigDecimal("100"), new BigDecimal("-2.50"))).isNull();
        assertThat(eval.computeRoePct(new BigDecimal("500"), new BigDecimal("-1000"))).isNull();
        assertThat(eval.computeDistanceFromHighPct(new BigDecimal("90"), new BigDecimal("100")))
            .isEqualByComparingTo("-10.0000");
    }

    @Test
    @DisplayName("PostEarningsReactionCalculator preserves inverse reaction (positive EPS surprise with negative price reaction)")
    void shouldPreserveInversePostEarningsReaction() {
        PostEarningsReactionCalculator calc = new PostEarningsReactionCalculator();
        BigDecimal epsSurprise = calc.computeSurprisePct(new BigDecimal("1.124"), new BigDecimal("1.000"));
        assertThat(epsSurprise).isEqualByComparingTo("12.4000");

        var reaction = calc.computePriceReaction(
            LocalDate.of(2026, 11, 25),
            ReleaseSession.AMC,
            new BigDecimal("140.00"),
            new BigDecimal("130.41"),
            true,
            calendar,
            holidays2026
        );
        // AMC on Nov 25 skips Thanksgiving (Nov 26) to post-release session Nov 27
        assertThat(reaction.preReleaseDate()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(reaction.postReleaseDate()).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(reaction.priceReactionPct()).isNegative();
        assertThat(reaction.referenceType()).isEqualTo(ReactionReferenceType.CLOSE_TO_CLOSE);
    }
}
