package com.cryptostocks.stocks.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InstitutionalFundRepository extends JpaRepository<InstitutionalFundEntity, UUID> {

    Optional<InstitutionalFundEntity> findByCik(String cik);

    @Query("""
        SELECT f FROM InstitutionalFundEntity f
        WHERE (:q IS NULL OR LOWER(f.fundName) LIKE CONCAT('%', LOWER(:q), '%')
               OR LOWER(COALESCE(f.managerName, '')) LIKE CONCAT('%', LOWER(:q), '%'))
        ORDER BY f.totalEquityValueUsd DESC
        """)
    Page<InstitutionalFundEntity> findFiltered(@Param("q") String q, Pageable pageable);
}
