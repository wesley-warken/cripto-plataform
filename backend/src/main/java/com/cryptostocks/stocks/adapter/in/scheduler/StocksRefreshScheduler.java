package com.cryptostocks.stocks.adapter.in.scheduler;

import com.cryptostocks.stocks.application.service.StocksIngestionService;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled refresh jobs for Stocks Intelligence (004), strictly gated by app.stocks.scheduler.enabled=true.
 */
@Component
@ConditionalOnProperty(prefix = "app.stocks.scheduler", name = "enabled", havingValue = "true")
public class StocksRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(StocksRefreshScheduler.class);

    private final StocksIngestionService ingestionService;
    private final Clock clock;

    public StocksRefreshScheduler(StocksIngestionService ingestionService, Clock clock) {
        this.ingestionService = ingestionService;
        this.clock = clock;
    }

    /** 15-minute intraday quote cycle during NYSE/Nasdaq regular hours. */
    @Scheduled(cron = "0 */15 9-16 * * MON-FRI", zone = "America/New_York")
    public void runIntradayQuotes() {
        log.debug("Running 15m US Stocks intraday quotes refresh cycle");
        ingestionService.refreshIntradayQuotesCycle();
    }

    /** Nightly 5Y OHLCV, Ta4j RSI-14/SMA, and Acceleration card recomputation. */
    @Scheduled(cron = "0 30 18 * * MON-FRI", zone = "America/New_York")
    public void runDailyOhlcvAndIndicators() {
        log.debug("Running nightly US Stocks OHLCV & indicator refresh cycle");
        ingestionService.refreshDailyOhlcvAndIndicatorsCycle();
    }

    /** Daily US Economic Calendar sync with Nasdaq -> FRED -> Stale failover. */
    @Scheduled(cron = "0 0 6 * * *", zone = "America/New_York")
    public void runDailyEconomicCalendar() {
        LocalDate today = LocalDate.now(clock.withZone(StocksConstants.NY_ZONE));
        ingestionService.refreshEconomicCalendarCycle(today);
    }

    /** Weekday Pre-Market Daily Report at 07:50 BRT (America/Sao_Paulo). */
    @Scheduled(cron = "0 50 7 * * MON-FRI", zone = "America/Sao_Paulo")
    public void runPreMarketReport() {
        ingestionService.generateDailyReportIfTradingDay(ReportEditionType.PRE_MARKET);
    }

    /** Weekday Market Close Daily Report checked at 13:15 ET (early close) & 16:15 ET (regular close). */
    @Scheduled(cron = "0 15 16 * * MON-FRI", zone = "America/New_York")
    public void runMarketCloseReport() {
        ingestionService.generateDailyReportIfTradingDay(ReportEditionType.MARKET_CLOSE);
    }
}
