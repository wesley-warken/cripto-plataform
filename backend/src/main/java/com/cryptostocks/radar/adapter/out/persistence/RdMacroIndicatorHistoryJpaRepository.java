package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.adapter.out.persistence.RdMacroIndicatorHistoryEntity.MacroHistoryId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RdMacroIndicatorHistoryJpaRepository
    extends JpaRepository<RdMacroIndicatorHistoryEntity, MacroHistoryId> {}
