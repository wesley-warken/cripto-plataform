package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.InsiderTransactionType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InsiderTradeRepository extends JpaRepository<InsiderTradeEntity, UUID> {

    Optional<InsiderTradeEntity> findBySecAccessionKey(String secAccessionKey);

    List<InsiderTradeEntity> findTop10ByTickerOrderByTransactionDateDesc(String ticker);

    @Query("""
        SELECT t FROM InsiderTradeEntity t
        JOIN StockInstrumentEntity i ON i.ticker = t.ticker
        WHERE (:ticker IS NULL OR t.ticker = UPPER(:ticker))
          AND (:txType IS NULL OR t.transactionType = :txType)
          AND (:dateFrom IS NULL OR t.transactionDate >= :dateFrom)
          AND (:dateTo IS NULL OR t.transactionDate <= :dateTo)
          AND (:q IS NULL OR LOWER(t.insiderName) LIKE CONCAT('%', LOWER(:q), '%')
               OR UPPER(t.ticker) LIKE CONCAT('%', UPPER(:q), '%')
               OR LOWER(i.companyName) LIKE CONCAT('%', LOWER(:q), '%'))
        """)
    Page<InsiderTradeEntity> findFiltered(
        @Param("ticker") String ticker,
        @Param("txType") InsiderTransactionType txType,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        @Param("q") String q,
        Pageable pageable
    );
}
