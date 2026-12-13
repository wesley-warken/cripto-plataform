package com.cryptostocks.stocks.domain.model;

import java.time.LocalDate;
import java.util.Objects;

public record UsMarketHoliday(
    LocalDate holidayDate,
    String holidayName,
    StocksEnums.HolidayClosureType closureType
) {
    public UsMarketHoliday {
        Objects.requireNonNull(holidayDate, "holidayDate must not be null");
        Objects.requireNonNull(holidayName, "holidayName must not be null");
        Objects.requireNonNull(closureType, "closureType must not be null");
    }
}
