package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.adapter.out.persistence.SectorPerformanceEntity.SectorPerformanceId;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SectorPerformanceRepository extends JpaRepository<SectorPerformanceEntity, SectorPerformanceId> {

    List<SectorPerformanceEntity> findByIdPeriodTypeOrderByReturnPctDesc(SectorPeriod periodType);
}
