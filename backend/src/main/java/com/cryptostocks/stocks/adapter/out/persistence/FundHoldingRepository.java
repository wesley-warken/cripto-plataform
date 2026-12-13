package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.HoldingChangeType;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FundHoldingRepository extends JpaRepository<FundHoldingEntity, UUID> {

    @Query("""
        SELECT h FROM FundHoldingEntity h
        WHERE h.fundId = :fundId
          AND (:changeType IS NULL OR h.changeType = :changeType)
          AND (:q IS NULL OR LOWER(h.issuerName) LIKE CONCAT('%', LOWER(:q), '%')
               OR UPPER(COALESCE(h.ticker, '')) LIKE CONCAT('%', UPPER(:q), '%'))
        ORDER BY h.portfolioWeightPct DESC
        """)
    Page<FundHoldingEntity> findByFundFiltered(
        @Param("fundId") UUID fundId,
        @Param("changeType") HoldingChangeType changeType,
        @Param("q") String q,
        Pageable pageable
    );
}
