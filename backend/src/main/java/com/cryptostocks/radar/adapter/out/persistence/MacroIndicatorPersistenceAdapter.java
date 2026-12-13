package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.adapter.out.persistence.RdMacroIndicatorHistoryEntity.MacroHistoryId;
import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.application.port.out.MacroIndicatorRepositoryPort;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class MacroIndicatorPersistenceAdapter implements MacroIndicatorRepositoryPort {

    private static final List<MacroIndicatorKey> CANONICAL_ORDER = List.of(
        MacroIndicatorKey.BTC_DAILY_SENTIMENT,
        MacroIndicatorKey.BTC_DOMINANCE,
        MacroIndicatorKey.USD_TREND,
        MacroIndicatorKey.GOLD_TREND
    );

    private final RdMacroIndicatorJpaRepository indicatorRepo;
    private final RdMacroIndicatorHistoryJpaRepository historyRepo;
    private final RadarPersistenceMapper mapper;

    public MacroIndicatorPersistenceAdapter(
        RdMacroIndicatorJpaRepository indicatorRepo,
        RdMacroIndicatorHistoryJpaRepository historyRepo,
        RadarPersistenceMapper mapper
    ) {
        this.indicatorRepo = indicatorRepo;
        this.historyRepo = historyRepo;
        this.mapper = mapper;
    }

    @Override
    public List<MacroIndicator> findAllOrdered() {
        Map<MacroIndicatorKey, MacroIndicator> byKey = new EnumMap<>(MacroIndicatorKey.class);
        for (RdMacroIndicatorEntity entity : indicatorRepo.findAll()) {
            MacroIndicator domain = mapper.toDomain(entity);
            byKey.put(domain.indicatorKey(), domain);
        }
        List<MacroIndicator> ordered = new ArrayList<>(4);
        for (MacroIndicatorKey key : CANONICAL_ORDER) {
            MacroIndicator item = byKey.get(key);
            if (item != null) {
                ordered.add(item);
            }
        }
        return List.copyOf(ordered);
    }

    @Override
    public Optional<MacroIndicator> findByKey(MacroIndicatorKey key) {
        return indicatorRepo.findById(key.name()).map(mapper::toDomain);
    }

    @Override
    public MacroIndicator save(MacroIndicator indicator) {
        return mapper.toDomain(indicatorRepo.save(mapper.toEntity(indicator)));
    }

    @Override
    public void recordHistory(
        MacroIndicatorKey key,
        Instant observedAt,
        BigDecimal numericValue,
        String classification,
        String sourceProvider
    ) {
        RdMacroIndicatorHistoryEntity entity = new RdMacroIndicatorHistoryEntity();
        entity.setId(new MacroHistoryId(key.name(), observedAt));
        entity.setNumericValue(numericValue);
        entity.setClassification(classification);
        entity.setSourceProvider(sourceProvider);
        historyRepo.save(entity);
    }
}
