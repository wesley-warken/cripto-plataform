package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EarningsEventRepository extends JpaRepository<EarningsEventEntity, UUID> {

    Optional<EarningsEventEntity> findByTickerAndFiscalQuarter(String ticker, String fiscalQuarter);

    List<EarningsEventEntity> findByTickerOrderByReportDateDesc(String ticker);

    @Query("""
        SELECT e FROM EarningsEventEntity e
        WHERE (:fromDate IS NULL OR e.reportDate >= :fromDate)
          AND (:toDate IS NULL OR e.reportDate <= :toDate)
          AND (:status IS NULL OR e.status = :status)
          AND (:search IS NULL OR UPPER(e.ticker) LIKE CONCAT('%', UPPER(:search), '%'))
        ORDER BY e.reportDate ASC, e.ticker ASC
        """)
    Page<EarningsEventEntity> findFiltered(
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
        @Param("status") EarningsStatus status,
        @Param("search") String search,
        Pageable pageable
    );
}
