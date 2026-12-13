package com.cryptostocks.stocks.adapter.out.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EconomicEventRepository extends JpaRepository<EconomicEventEntity, UUID> {

    Optional<EconomicEventEntity> findByEventKey(String eventKey);

    @Query("""
        SELECT e FROM EconomicEventEntity e
        WHERE e.eventDate >= :dateFrom
          AND e.eventDate <= :dateTo
        ORDER BY e.eventDate ASC, e.scheduledAtUtc ASC
        """)
    List<EconomicEventEntity> findInDateRange(
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo
    );

    @Query("""
        SELECT e FROM EconomicEventEntity e
        WHERE e.eventDate >= :dateFrom
          AND e.eventDate <= :dateTo
          AND e.importanceLevel IN :levels
        ORDER BY e.eventDate ASC, e.scheduledAtUtc ASC
        """)
    List<EconomicEventEntity> findInDateRangeAndImportance(
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        @Param("levels") Collection<Short> levels
    );
}
