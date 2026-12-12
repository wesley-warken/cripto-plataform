package com.cryptostocks.platform.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GlobalPreferenceJpaRepository extends JpaRepository<GlobalPreferenceJpaEntity, UUID> {
}
