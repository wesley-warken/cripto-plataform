package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccelerationCardRepository extends JpaRepository<AccelerationCardEntity, UUID> {

    Optional<AccelerationCardEntity> findByTickerAndCalculationDate(String ticker, LocalDate calculationDate);

    @Query("SELECT MAX(a.calculationDate) FROM AccelerationCardEntity a")
    Optional<LocalDate> findLatestCalculationDate();

    @Query("""
        SELECT a FROM AccelerationCardEntity a
        JOIN StockInstrumentEntity i ON i.ticker = a.ticker
        WHERE a.calculationDate = :calcDate
          AND (:stage IS NULL OR a.stage = :stage)
          AND (:minScore IS NULL OR a.score >= :minScore)
          AND (:sector IS NULL OR i.sectorCode = :sector)
          AND (:q IS NULL OR UPPER(a.ticker) LIKE CONCAT('%', UPPER(:q), '%')
               OR LOWER(i.companyName) LIKE CONCAT('%', LOWER(:q), '%'))
        ORDER BY a.score DESC, a.ticker ASC
        """)
    Page<AccelerationCardEntity> findLatestFiltered(
        @Param("calcDate") LocalDate calcDate,
        @Param("stage") AccelerationStage stage,
        @Param("minScore") Short minScore,
        @Param("sector") SectorCode sector,
        @Param("q") String q,
        Pageable pageable
    );
}
