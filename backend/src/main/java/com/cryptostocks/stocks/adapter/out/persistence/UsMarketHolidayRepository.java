package com.cryptostocks.stocks.adapter.out.persistence;

import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsMarketHolidayRepository extends JpaRepository<UsMarketHolidayEntity, LocalDate> {
}
