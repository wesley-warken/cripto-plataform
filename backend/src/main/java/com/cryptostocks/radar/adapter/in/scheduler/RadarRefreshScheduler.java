package com.cryptostocks.radar.adapter.in.scheduler;

import com.cryptostocks.radar.application.port.in.RunMacroRefreshUseCase;
import com.cryptostocks.radar.application.port.in.RunRadarCycleUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Staggered free-tier schedulers for Radar Crypto (disabled during tests via app.radar.scheduler.enabled=false):
 * - 60s spot quote refresh (Binance ticker/24hr)
 * - 5m technical snapshot cycle (Top 250)
 * - 15m macro header refresh (4 indicators)
 * - 15m staggered OHLCV candle reconciliation
 */
@Component
@ConditionalOnProperty(name = "app.radar.scheduler.enabled", havingValue = "true")
public class RadarRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(RadarRefreshScheduler.class);

    private final RunRadarCycleUseCase radarCycleUseCase;
    private final RunMacroRefreshUseCase macroRefreshUseCase;

    public RadarRefreshScheduler(
        RunRadarCycleUseCase radarCycleUseCase,
        RunMacroRefreshUseCase macroRefreshUseCase
    ) {
        this.radarCycleUseCase = radarCycleUseCase;
        this.macroRefreshUseCase = macroRefreshUseCase;
    }

    @Scheduled(initialDelayString = "15000", fixedDelayString = "60000")
    public void refreshSpotQuotes60s() {
        try {
            int count = radarCycleUseCase.refreshSpotQuotes60s();
            log.debug("Radar 60s spot quote refresh updated {} assets", count);
        } catch (RuntimeException ex) {
            log.warn("Radar 60s spot quote refresh failed cleanly: {}", ex.getClass().getSimpleName());
        }
    }

    @Scheduled(initialDelayString = "20000", fixedDelayString = "300000")
    public void runTechnicalCycle5m() {
        try {
            var cycle = radarCycleUseCase.runTechnicalCycle();
            log.info("Radar 5m cycle completed status={} processed={} degraded={}",
                cycle.status(), cycle.assetsProcessed(), cycle.assetsDegraded());
        } catch (RuntimeException ex) {
            log.warn("Radar 5m cycle failed cleanly: {}", ex.getClass().getSimpleName());
        }
    }

    @Scheduled(initialDelayString = "10000", fixedDelayString = "900000")
    public void refreshMacroHeader15m() {
        try {
            macroRefreshUseCase.refreshAllMacroIndicators();
        } catch (RuntimeException ex) {
            log.warn("Radar 15m macro refresh failed cleanly: {}", ex.getClass().getSimpleName());
        }
    }

    @Scheduled(initialDelayString = "30000", fixedDelayString = "900000")
    public void reconcileOhlcv15m() {
        try {
            int count = radarCycleUseCase.reconcileOhlcvCandles();
            log.debug("Radar OHLCV reconciliation upserted {} candles", count);
        } catch (RuntimeException ex) {
            log.warn("Radar OHLCV reconciliation failed cleanly: {}", ex.getClass().getSimpleName());
        }
    }
}
