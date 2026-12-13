package com.cryptostocks.stocks.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IpoEventRepository extends JpaRepository<IpoEventEntity, UUID> {

    Optional<IpoEventEntity> findByTickerAndExpectedDate(String ticker, LocalDate expectedDate);

    List<IpoEventEntity> findByExpectedDateGreaterThanEqualOrderByExpectedDateAsc(LocalDate fromDate, Pageable pageable);
}
