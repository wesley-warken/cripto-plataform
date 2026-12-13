package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.HolidayClosureType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "st_us_market_holiday")
public class UsMarketHolidayEntity {

    @Id
    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(name = "holiday_name", nullable = false, length = 80)
    private String holidayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "closure_type", nullable = false, length = 16)
    private HolidayClosureType closureType;

    protected UsMarketHolidayEntity() {
    }

    public UsMarketHolidayEntity(LocalDate holidayDate, String holidayName, HolidayClosureType closureType) {
        this.holidayDate = holidayDate;
        this.holidayName = holidayName;
        this.closureType = closureType;
    }

    public LocalDate getHolidayDate() { return holidayDate; }
    public String getHolidayName() { return holidayName; }
    public HolidayClosureType getClosureType() { return closureType; }
}
