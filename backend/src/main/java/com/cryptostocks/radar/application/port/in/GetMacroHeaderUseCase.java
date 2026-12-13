package com.cryptostocks.radar.application.port.in;

import com.cryptostocks.radar.domain.model.MacroIndicator;
import java.time.Instant;
import java.util.List;

public interface GetMacroHeaderUseCase {

    MacroHeaderResult getMacroHeader();

    record MacroHeaderResult(
        List<MacroIndicator> indicators,
        int refreshCadenceMinutes,
        Instant asOf,
        String nonAdvisoryNotice
    ) {}
}
