package com.cryptostocks.stocks.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EtfConstituentRepository extends JpaRepository<EtfConstituentEntity, UUID> {

    @Query("""
        SELECT c FROM EtfConstituentEntity c
        WHERE c.etfTicker = UPPER(:etfTicker)
          AND (:q IS NULL OR UPPER(c.constituentTicker) LIKE CONCAT('%', UPPER(:q), '%')
               OR LOWER(c.constituentName) LIKE CONCAT('%', LOWER(:q), '%'))
        ORDER BY c.weightPct DESC
        """)
    Page<EtfConstituentEntity> findByEtfFiltered(
        @Param("etfTicker") String etfTicker,
        @Param("q") String q,
        Pageable pageable
    );
}
