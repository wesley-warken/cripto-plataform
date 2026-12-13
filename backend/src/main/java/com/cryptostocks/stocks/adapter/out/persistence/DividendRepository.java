package com.cryptostocks.stocks.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DividendRepository extends JpaRepository<DividendEntity, UUID> {

    @Query("""
        SELECT d FROM DividendEntity d
        JOIN StockInstrumentEntity i ON i.ticker = d.ticker
        WHERE (:q IS NULL OR UPPER(d.ticker) LIKE CONCAT('%', UPPER(:q), '%')
               OR LOWER(i.companyName) LIKE CONCAT('%', LOWER(:q), '%'))
          AND (:minYield IS NULL OR d.annualizedYieldPct >= :minYield)
          AND (:dateFrom IS NULL OR d.exDividendDate >= :dateFrom)
          AND (:dateTo IS NULL OR d.exDividendDate <= :dateTo)
        """)
    Page<DividendEntity> findFiltered(
        @Param("q") String q,
        @Param("minYield") BigDecimal minYield,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        Pageable pageable
    );
}
