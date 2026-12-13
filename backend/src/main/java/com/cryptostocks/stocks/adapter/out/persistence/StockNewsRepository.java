package com.cryptostocks.stocks.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockNewsRepository extends JpaRepository<StockNewsEntity, UUID> {

    Optional<StockNewsEntity> findByCanonicalUrlHash(String canonicalUrlHash);

    List<StockNewsEntity> findByIdIn(Collection<UUID> ids);

    @Query("""
        SELECT DISTINCT n FROM StockNewsEntity n
        LEFT JOIN StockNewsTickerEntity nt ON nt.id.newsId = n.id
        WHERE (:ticker IS NULL OR nt.id.ticker = UPPER(:ticker))
          AND (:q IS NULL OR LOWER(n.title) LIKE CONCAT('%', LOWER(:q), '%')
               OR LOWER(COALESCE(n.summary, '')) LIKE CONCAT('%', LOWER(:q), '%')
               OR UPPER(COALESCE(nt.id.ticker, '')) LIKE CONCAT('%', UPPER(:q), '%'))
        ORDER BY n.publishedAt DESC
        """)
    Page<StockNewsEntity> findFiltered(
        @Param("ticker") String ticker,
        @Param("q") String query,
        Pageable pageable
    );
}
