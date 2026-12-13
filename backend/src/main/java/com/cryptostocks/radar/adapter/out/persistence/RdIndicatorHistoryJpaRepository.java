package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.adapter.out.persistence.RdIndicatorHistoryEntity.IndicatorHistoryId;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RdIndicatorHistoryJpaRepository
    extends JpaRepository<RdIndicatorHistoryEntity, IndicatorHistoryId> {

    @Query("""
        SELECT h FROM RdIndicatorHistoryEntity h
        WHERE h.id.symbol = :symbol AND h.id.recordedAt <= :cutoff
        ORDER BY h.id.recordedAt DESC
        """)
    List<RdIndicatorHistoryEntity> findLatestBefore(
        @Param("symbol") String symbol,
        @Param("cutoff") Instant cutoff,
        Pageable pageable
    );
}
