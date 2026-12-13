package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.EtfCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EtfRepository extends JpaRepository<EtfEntity, String> {

    @Query("""
        SELECT e FROM EtfEntity e
        WHERE (:category IS NULL OR e.category = :category)
          AND (:q IS NULL OR UPPER(e.ticker) LIKE CONCAT('%', UPPER(:q), '%')
               OR LOWER(e.name) LIKE CONCAT('%', LOWER(:q), '%')
               OR LOWER(e.themeLabelPt) LIKE CONCAT('%', LOWER(:q), '%'))
        ORDER BY e.aumUsd DESC NULLS LAST, e.ticker ASC
        """)
    Page<EtfEntity> findFiltered(
        @Param("category") EtfCategory category,
        @Param("q") String q,
        Pageable pageable
    );
}
