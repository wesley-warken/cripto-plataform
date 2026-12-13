package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockInstrumentRepository extends JpaRepository<StockInstrumentEntity, String> {

    List<StockInstrumentEntity> findByTop200TrueAndActiveTrueOrderByMarketCapRankAsc();

    List<StockInstrumentEntity> findBySectorCodeAndActiveTrueOrderByMarketCapRankAsc(SectorCode sectorCode);

    List<StockInstrumentEntity> findByTickerIn(Collection<String> tickers);

    @Query("""
        SELECT i FROM StockInstrumentEntity i
        WHERE i.active = true
          AND (UPPER(i.ticker) LIKE CONCAT(UPPER(:q), '%')
               OR LOWER(i.companyName) LIKE CONCAT('%', LOWER(:q), '%'))
        ORDER BY CASE WHEN UPPER(i.ticker) = UPPER(:q) THEN 0
                      WHEN UPPER(i.ticker) LIKE CONCAT(UPPER(:q), '%') THEN 1
                      ELSE 2 END,
                 CASE WHEN i.top200 = true THEN 0 ELSE 1 END,
                 i.marketCapRank ASC NULLS LAST
        """)
    List<StockInstrumentEntity> searchByTickerOrName(@Param("q") String query, Pageable pageable);
}
