package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.adapter.persistence.FxRateHistoryEntity.FxRateHistoryId;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FxRateHistoryRepository extends JpaRepository<FxRateHistoryEntity, FxRateHistoryId> {

    Optional<FxRateHistoryEntity> findFirstByIdPairCodeAndIdRecordedAtLessThanEqualOrderByIdRecordedAtDesc(
        String pairCode,
        Instant recordedAt
    );
}
