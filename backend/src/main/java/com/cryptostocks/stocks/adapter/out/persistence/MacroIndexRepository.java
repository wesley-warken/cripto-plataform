package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.MacroIndexCode;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MacroIndexRepository extends JpaRepository<MacroIndexEntity, MacroIndexCode> {

    List<MacroIndexEntity> findAllByOrderByIndexCodeAsc();
}
