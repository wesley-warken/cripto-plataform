package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.adapter.out.persistence.StockNewsTickerEntity.StockNewsTickerId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockNewsTickerRepository extends JpaRepository<StockNewsTickerEntity, StockNewsTickerId> {

    List<StockNewsTickerEntity> findByIdNewsIdIn(Collection<UUID> newsIds);
}
