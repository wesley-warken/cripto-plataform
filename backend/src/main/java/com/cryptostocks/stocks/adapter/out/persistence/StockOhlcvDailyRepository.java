package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.adapter.out.persistence.StockOhlcvDailyEntity.StockOhlcvDailyId;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockOhlcvDailyRepository extends JpaRepository<StockOhlcvDailyEntity, StockOhlcvDailyId> {

    @Query("""
        SELECT o FROM StockOhlcvDailyEntity o
        WHERE o.id.ticker = :ticker
          AND o.tradeDate >= :fromDate
          AND o.tradeDate <= :toDate
        ORDER BY o.tradeDate ASC
        """)
    List<StockOhlcvDailyEntity> findByTickerAndDateRange(
        @Param("ticker") String ticker,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate
    );

    @Query("""
        SELECT o FROM StockOhlcvDailyEntity o
        WHERE o.id.ticker = :ticker
        ORDER BY o.tradeDate ASC
        """)
    List<StockOhlcvDailyEntity> findAllByTickerOrderByTradeDateAsc(@Param("ticker") String ticker);

    @Query("""
        SELECT o FROM StockOhlcvDailyEntity o
        WHERE o.id.ticker IN :tickers
          AND o.tradeDate >= :fromDate
        ORDER BY o.id.ticker ASC, o.tradeDate ASC
        """)
    List<StockOhlcvDailyEntity> findBatchSince(
        @Param("tickers") Collection<String> tickers,
        @Param("fromDate") LocalDate fromDate
    );
}
