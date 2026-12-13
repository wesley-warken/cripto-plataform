package com.cryptostocks.radar.application.port.in;

import com.cryptostocks.radar.domain.model.CycleExecution;

public interface RunRadarCycleUseCase {

    CycleExecution runTechnicalCycle();

    int refreshSpotQuotes60s();

    int reconcileOhlcvCandles();
}
