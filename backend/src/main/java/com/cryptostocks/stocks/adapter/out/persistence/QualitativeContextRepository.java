package com.cryptostocks.stocks.adapter.out.persistence;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QualitativeContextRepository extends JpaRepository<QualitativeContextEntity, UUID> {

    Optional<QualitativeContextEntity> findByTickerAndSnapshotDate(String ticker, LocalDate snapshotDate);
}
