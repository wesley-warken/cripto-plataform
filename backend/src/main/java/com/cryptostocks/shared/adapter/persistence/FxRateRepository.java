package com.cryptostocks.shared.adapter.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FxRateRepository extends JpaRepository<FxRateEntity, String> {

    Optional<FxRateEntity> findByPairCode(String pairCode);
}
