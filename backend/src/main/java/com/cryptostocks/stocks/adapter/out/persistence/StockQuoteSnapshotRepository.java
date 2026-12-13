package com.cryptostocks.stocks.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StockQuoteSnapshotRepository extends JpaRepository<StockQuoteSnapshotEntity, String> {

    List<StockQuoteSnapshotEntity> findByTickerIn(Collection<String> tickers);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q ORDER BY q.dailyChangePct DESC")
    List<StockQuoteSnapshotEntity> findTopGainers(Pageable pageable);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q ORDER BY q.dailyChangePct ASC")
    List<StockQuoteSnapshotEntity> findTopLosers(Pageable pageable);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q ORDER BY q.dollarVolumeUsd DESC")
    List<StockQuoteSnapshotEntity> findMostActive(Pageable pageable);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q WHERE q.shortInterestPct IS NOT NULL ORDER BY q.shortInterestPct DESC")
    List<StockQuoteSnapshotEntity> findTopShortInterest(Pageable pageable);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q WHERE q.rsi14 IS NOT NULL ORDER BY q.rsi14 ASC")
    List<StockQuoteSnapshotEntity> findMostOversold(Pageable pageable);

    @Query("SELECT q FROM StockQuoteSnapshotEntity q WHERE q.rsi14 IS NOT NULL ORDER BY q.rsi14 DESC")
    List<StockQuoteSnapshotEntity> findMostOverbought(Pageable pageable);
}
