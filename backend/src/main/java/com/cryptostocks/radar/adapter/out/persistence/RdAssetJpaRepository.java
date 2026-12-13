package com.cryptostocks.radar.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RdAssetJpaRepository extends JpaRepository<RdAssetEntity, String> {

    List<RdAssetEntity> findByInTop250TrueOrderByMarketCapRankAsc();

    List<RdAssetEntity> findBySymbolInOrderByMarketCapRankAsc(Collection<String> symbols);
}
