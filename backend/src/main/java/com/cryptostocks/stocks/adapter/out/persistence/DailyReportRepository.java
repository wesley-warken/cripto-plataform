package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyReportRepository extends JpaRepository<DailyReportEntity, UUID> {

    Optional<DailyReportEntity> findByTradingDateAndEditionType(LocalDate tradingDate, ReportEditionType editionType);

    Optional<DailyReportEntity> findFirstByOrderByTradingDateDescGeneratedAtUtcDesc();

    @Query("""
        SELECT r FROM DailyReportEntity r
        WHERE (:editionType IS NULL OR r.editionType = :editionType)
          AND (:dateFrom IS NULL OR r.tradingDate >= :dateFrom)
          AND (:dateTo IS NULL OR r.tradingDate <= :dateTo)
        ORDER BY r.tradingDate DESC, r.generatedAtUtc DESC
        """)
    Page<DailyReportEntity> findFiltered(
        @Param("editionType") ReportEditionType editionType,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        Pageable pageable
    );
}
