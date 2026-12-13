package com.cryptostocks.radar.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RdCycleExecutionJpaRepository extends JpaRepository<RdCycleExecutionEntity, UUID> {

    Optional<RdCycleExecutionEntity> findTopByOrderByStartedAtDesc();
}
