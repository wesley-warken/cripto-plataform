package com.cryptostocks.platform.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeepChartAnalysisJpaRepository extends JpaRepository<DeepChartAnalysisJpaEntity, UUID> {

    Page<DeepChartAnalysisJpaEntity> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId, Pageable pageable);

    Optional<DeepChartAnalysisJpaEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    long deleteByIdAndOwnerId(UUID id, UUID ownerId);
}
