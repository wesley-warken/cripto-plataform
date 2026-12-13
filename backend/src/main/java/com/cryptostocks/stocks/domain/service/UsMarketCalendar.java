package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.HolidayClosureType;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Map;

/**
 * Pure domain calendar for NYSE / Nasdaq sessions (America/New_York) and BRT report schedules (America/Sao_Paulo).
 * Backed by Single Source of Truth holiday map from st_us_market_holiday (V042).
 */
public final class UsMarketCalendar {

    public static final LocalTime PRE_MARKET_OPEN_ET = LocalTime.of(4, 0);
    public static final LocalTime REGULAR_OPEN_ET = LocalTime.of(9, 30);
    public static final LocalTime REGULAR_CLOSE_ET = LocalTime.of(16, 0);
    public static final LocalTime EARLY_CLOSE_ET = LocalTime.of(13, 0);
    public static final LocalTime AFTER_HOURS_CLOSE_ET = LocalTime.of(20, 0);
    public static final LocalTime PRE_MARKET_REPORT_BRT = LocalTime.of(7, 50);

    public record SessionEvaluation(
        boolean tradingDay,
        MarketSessionState sessionState,
        String holidayName,
        LocalDate currentOrLastTradingDate,
        LocalDate previousCompletedTradingDate,
        LocalDate nextTradingDate,
        Instant currentSessionOpenUtc,
        Instant currentSessionCloseUtc,
        Instant nextRegularOpenUtc,
        Instant nextRegularCloseUtc
    ) {
    }

    public boolean isTradingDay(LocalDate nyDate, Map<LocalDate, UsMarketHoliday> holidays) {
        DayOfWeek dow = nyDate.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            return false;
        }
        UsMarketHoliday holiday = holidays.get(nyDate);
        return holiday == null || holiday.closureType() != HolidayClosureType.FULL_CLOSE;
    }

    public boolean isEarlyClose(LocalDate nyDate, Map<LocalDate, UsMarketHoliday> holidays) {
        UsMarketHoliday holiday = holidays.get(nyDate);
        return holiday != null && holiday.closureType() == HolidayClosureType.EARLY_CLOSE_1300;
    }

    public LocalTime regularCloseTimeEt(LocalDate nyDate, Map<LocalDate, UsMarketHoliday> holidays) {
        return isEarlyClose(nyDate, holidays) ? EARLY_CLOSE_ET : REGULAR_CLOSE_ET;
    }

    public LocalDate previousTradingDay(LocalDate fromNyDate, Map<LocalDate, UsMarketHoliday> holidays) {
        LocalDate cursor = fromNyDate.minusDays(1);
        while (!isTradingDay(cursor, holidays)) {
            cursor = cursor.minusDays(1);
        }
        return cursor;
    }

    public LocalDate nextTradingDay(LocalDate fromNyDate, Map<LocalDate, UsMarketHoliday> holidays) {
        LocalDate cursor = fromNyDate.plusDays(1);
        while (!isTradingDay(cursor, holidays)) {
            cursor = cursor.plusDays(1);
        }
        return cursor;
    }

    public SessionEvaluation evaluate(Instant atUtc, Map<LocalDate, UsMarketHoliday> holidays) {
        ZonedDateTime nyNow = atUtc.atZone(StocksConstants.NY_ZONE);
        LocalDate nyDate = nyNow.toLocalDate();
        LocalTime nyTime = nyNow.toLocalTime();
        UsMarketHoliday todayHoliday = holidays.get(nyDate);
        boolean tradingDay = isTradingDay(nyDate, holidays);
        String holidayName = todayHoliday != null ? todayHoliday.holidayName() : null;

        LocalDate nextTradingDate = nextTradingDay(nyDate, holidays);
        Instant nextOpenUtc = ZonedDateTime.of(nextTradingDate, REGULAR_OPEN_ET, StocksConstants.NY_ZONE).toInstant();
        Instant nextCloseUtc = ZonedDateTime.of(
            nextTradingDate,
            regularCloseTimeEt(nextTradingDate, holidays),
            StocksConstants.NY_ZONE
        ).toInstant();

        if (!tradingDay) {
            LocalDate lastTradingDate = previousTradingDay(nyDate, holidays);
            return new SessionEvaluation(
                false,
                MarketSessionState.CLOSED,
                holidayName,
                lastTradingDate,
                lastTradingDate,
                nextTradingDate,
                null,
                null,
                nextOpenUtc,
                nextCloseUtc
            );
        }

        LocalTime closeEt = regularCloseTimeEt(nyDate, holidays);
        Instant currentOpenUtc = ZonedDateTime.of(nyDate, REGULAR_OPEN_ET, StocksConstants.NY_ZONE).toInstant();
        Instant currentCloseUtc = ZonedDateTime.of(nyDate, closeEt, StocksConstants.NY_ZONE).toInstant();

        MarketSessionState state;
        LocalDate previousCompleted;
        if (nyTime.isBefore(PRE_MARKET_OPEN_ET)) {
            state = MarketSessionState.CLOSED;
            previousCompleted = previousTradingDay(nyDate, holidays);
        } else if (nyTime.isBefore(REGULAR_OPEN_ET)) {
            state = MarketSessionState.PRE_MARKET;
            previousCompleted = previousTradingDay(nyDate, holidays);
        } else if (nyTime.isBefore(closeEt)) {
            state = MarketSessionState.OPEN;
            previousCompleted = previousTradingDay(nyDate, holidays);
        } else if (nyTime.isBefore(AFTER_HOURS_CLOSE_ET)) {
            state = MarketSessionState.AFTER_HOURS;
            previousCompleted = nyDate;
        } else {
            state = MarketSessionState.CLOSED;
            previousCompleted = nyDate;
        }

        return new SessionEvaluation(
            true,
            state,
            holidayName,
            nyDate,
            previousCompleted,
            nextTradingDate,
            currentOpenUtc,
            currentCloseUtc,
            nextOpenUtc,
            nextCloseUtc
        );
    }

    /**
     * Resolves the next scheduled report publication instant (07:50 BRT for PRE_MARKET or 16:15/13:15 ET for CLOSE).
     */
    public Instant nextExpectedReportPublicationUtc(Instant atUtc, Map<LocalDate, UsMarketHoliday> holidays) {
        ZonedDateTime nyNow = atUtc.atZone(StocksConstants.NY_ZONE);
        LocalDate nyDate = nyNow.toLocalDate();

        if (isTradingDay(nyDate, holidays)) {
            Instant todayPreMarket = ZonedDateTime.of(nyDate, PRE_MARKET_REPORT_BRT, StocksConstants.BRT_ZONE).toInstant();
            if (atUtc.isBefore(todayPreMarket)) {
                return todayPreMarket;
            }
            LocalTime closeReportEt = isEarlyClose(nyDate, holidays) ? LocalTime.of(13, 15) : LocalTime.of(16, 15);
            Instant todayClose = ZonedDateTime.of(nyDate, closeReportEt, StocksConstants.NY_ZONE).toInstant();
            if (atUtc.isBefore(todayClose)) {
                return todayClose;
            }
        }
        LocalDate nextTrading = nextTradingDay(nyDate, holidays);
        return ZonedDateTime.of(nextTrading, PRE_MARKET_REPORT_BRT, StocksConstants.BRT_ZONE).toInstant();
    }

    /**
     * Returns whether the market close report window (16:15 ET regular or 13:15 ET early close) has been reached.
     */
    public boolean isAtOrAfterCloseReportTime(Instant atUtc, Map<LocalDate, UsMarketHoliday> holidays) {
        ZonedDateTime nyNow = atUtc.atZone(StocksConstants.NY_ZONE);
        LocalDate nyDate = nyNow.toLocalDate();
        if (!isTradingDay(nyDate, holidays)) {
            return false;
        }
        LocalTime closeReportEt = isEarlyClose(nyDate, holidays) ? LocalTime.of(13, 15) : LocalTime.of(16, 15);
        return !nyNow.toLocalTime().isBefore(closeReportEt);
    }
}
