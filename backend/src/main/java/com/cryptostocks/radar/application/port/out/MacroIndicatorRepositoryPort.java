package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MacroIndicatorRepositoryPort {

    List<MacroIndicator> findAllOrdered();

    Optional<MacroIndicator> findByKey(MacroIndicatorKey key);

    MacroIndicator save(MacroIndicator indicator);

    void recordHistory(
        MacroIndicatorKey key,
        Instant observedAt,
        BigDecimal numericValue,
        String classification,
        String sourceProvider
    );
}
