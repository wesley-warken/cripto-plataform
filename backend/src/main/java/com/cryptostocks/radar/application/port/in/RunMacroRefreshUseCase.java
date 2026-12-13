package com.cryptostocks.radar.application.port.in;

import com.cryptostocks.radar.domain.model.MacroIndicator;
import java.util.List;

public interface RunMacroRefreshUseCase {

    List<MacroIndicator> refreshAllMacroIndicators();
}
