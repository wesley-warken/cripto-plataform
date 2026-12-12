package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.MarketType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SharedAssetRepository extends JpaRepository<SharedAssetEntity, UUID> {

    Optional<SharedAssetEntity> findBySymbolAndMarketType(String symbol, MarketType marketType);

    Optional<SharedAssetEntity> findFirstBySymbolIgnoreCaseAndActiveTrueOrderByMarketCapRankAsc(String symbol);

    Optional<SharedAssetEntity> findFirstByDisplayNameIgnoreCaseAndActiveTrueOrderByMarketCapRankAsc(String displayName);

    List<SharedAssetEntity> findAllByIdIn(Collection<UUID> ids);
}
