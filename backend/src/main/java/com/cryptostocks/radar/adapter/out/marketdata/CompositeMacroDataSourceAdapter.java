package com.cryptostocks.radar.adapter.out.marketdata;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort;
import com.cryptostocks.radar.application.port.out.MacroDataSourcePort;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Composite macro data source combining 100% free public providers with automatic failover:
 * - BTC Sentiment: Alternative.me
 * - USD Trend: Yahoo Finance DX-Y.NYB -> FRED DTWEXBGS
 * - Gold Trend: Yahoo Finance GC=F -> Binance PAXGUSDT (24/7 tokenized physical gold fallback)
 */
@Component
public class CompositeMacroDataSourceAdapter implements MacroDataSourcePort {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final AlternativeMeAdapter alternativeMe;
    private final YahooMacroAdapter yahooMacro;
    private final FredMacroAdapter fredMacro;
    private final BinanceMarketPort binanceMarket;
    private final Clock clock;

    public CompositeMacroDataSourceAdapter(
        AlternativeMeAdapter alternativeMe,
        YahooMacroAdapter yahooMacro,
        FredMacroAdapter fredMacro,
        BinanceMarketPort binanceMarket,
        Clock clock
    ) {
        this.alternativeMe = alternativeMe;
        this.yahooMacro = yahooMacro;
        this.fredMacro = fredMacro;
        this.binanceMarket = binanceMarket;
        this.clock = clock;
    }

    @Override
    public Optional<FearGreedReading> fetchFearAndGreed() {
        return alternativeMe.fetchLatest();
    }

    @Override
    public Optional<MacroSeriesReading> fetchUsdIndexSeries() {
        Optional<MacroSeriesReading> yahoo = yahooMacro.fetchDailySeries("DX-Y.NYB");
        if (yahoo.isPresent()) {
            return yahoo;
        }
        return fredMacro.fetchUsdBroadIndex();
    }

    @Override
    public Optional<MacroSeriesReading> fetchGoldSeries() {
        Optional<MacroSeriesReading> yahoo = yahooMacro.fetchDailySeries("GC=F");
        if (yahoo.isPresent()) {
            return yahoo;
        }
        List<OhlcvCandle> paxgCandles = binanceMarket.fetchKlines("PAXG", "PAXGUSDT", RadarTimeframe.D1, 60);
        if (paxgCandles.isEmpty()) {
            return Optional.empty();
        }
        List<BigDecimal> closes = paxgCandles.stream().map(OhlcvCandle::closePrice).toList();
        BigDecimal latest = closes.get(closes.size() - 1);
        BigDecimal changePct = null;
        if (closes.size() >= 2) {
            BigDecimal prev = closes.get(closes.size() - 2);
            if (prev.signum() > 0) {
                changePct = latest.subtract(prev, MC)
                    .divide(prev, MC)
                    .multiply(HUNDRED, MC)
                    .setScale(4, RoundingMode.HALF_EVEN);
            }
        }
        return Optional.of(new MacroSeriesReading(latest, changePct, closes, "BINANCE_PAXG", Instant.now(clock)));
    }
}
