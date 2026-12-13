package com.cryptostocks.radar.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RdAssetSnapshotJpaRepository extends JpaRepository<RdAssetSnapshotEntity, String> {

    List<RdAssetSnapshotEntity> findAllByOrderByMarketCapRankAsc();

    List<RdAssetSnapshotEntity> findBySymbolInOrderByMarketCapRankAsc(Collection<String> symbols);
}
