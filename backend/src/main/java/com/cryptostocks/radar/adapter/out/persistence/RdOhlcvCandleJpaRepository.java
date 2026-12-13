package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.adapter.out.persistence.RdOhlcvCandleEntity.CandleId;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RdOhlcvCandleJpaRepository extends JpaRepository<RdOhlcvCandleEntity, CandleId> {

    @Query("""
        SELECT c FROM RdOhlcvCandleEntity c
        WHERE c.id.symbol = :symbol AND c.id.timeframe = :timeframe
        ORDER BY c.id.openTime DESC
        """)
    List<RdOhlcvCandleEntity> findLatestDesc(
        @Param("symbol") String symbol,
        @Param("timeframe") String timeframe,
        Pageable pageable
    );

    @Query("""
        SELECT c FROM RdOhlcvCandleEntity c
        WHERE c.id.symbol = :symbol AND c.id.timeframe = '1d' AND c.closed = true
        ORDER BY c.id.openTime DESC
        """)
    List<RdOhlcvCandleEntity> findLatestClosedDailyDesc(
        @Param("symbol") String symbol,
        Pageable pageable
    );
}
