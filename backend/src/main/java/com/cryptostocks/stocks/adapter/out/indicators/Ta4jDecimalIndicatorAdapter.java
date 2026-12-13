package com.cryptostocks.stocks.adapter.out.indicators;

import com.cryptostocks.stocks.application.port.out.TechnicalIndicatorCalculatorPort;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;
import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseBarSeriesBuilder;
import org.ta4j.core.indicators.RSIIndicator;
import org.ta4j.core.indicators.averages.SMAIndicator;
import org.ta4j.core.indicators.helpers.ClosePriceIndicator;
import org.ta4j.core.num.DecimalNumFactory;
import org.ta4j.core.num.Num;
import org.ta4j.core.num.NumFactory;

/**
 * Isolates Ta4j 0.29.0 strictly inside adapter/out/indicators using DecimalNum (MathContext 20, HALF_EVEN).
 * Returns null for RSI-14 when fewer than 15 daily sessions exist (data-model.md).
 */
@Component
public class Ta4jDecimalIndicatorAdapter implements TechnicalIndicatorCalculatorPort {

    private static final NumFactory DECIMAL_FACTORY =
        DecimalNumFactory.getInstance(StocksConstants.DECIMAL_MC);

    @Override
    public TechnicalSnapshot calculate(List<StockOhlcvBar> chronologicalBars) {
        if (chronologicalBars == null || chronologicalBars.isEmpty()) {
            return TechnicalSnapshot.empty();
        }

        BarSeries series = new BaseBarSeriesBuilder()
            .withName("stocks-daily")
            .withNumFactory(DECIMAL_FACTORY)
            .build();

        for (StockOhlcvBar bar : chronologicalBars) {
            series.barBuilder()
                .timePeriod(Duration.ofDays(1))
                .endTime(bar.bucketTime())
                .openPrice(bar.openPrice())
                .highPrice(bar.highPrice())
                .lowPrice(bar.lowPrice())
                .closePrice(bar.closePrice())
                .volume(bar.volume())
                .add();
        }

        int count = series.getBarCount();
        int endIndex = series.getEndIndex();
        ClosePriceIndicator closePrice = new ClosePriceIndicator(series);

        BigDecimal rsi14 = null;
        if (count >= 15) {
            Num val = new RSIIndicator(closePrice, 14).getValue(endIndex);
            if (val != null && !val.isNaN()) {
                BigDecimal raw = val.bigDecimalValue().setScale(4, RoundingMode.HALF_EVEN);
                if (raw.compareTo(BigDecimal.ZERO) < 0) {
                    raw = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN);
                } else if (raw.compareTo(new BigDecimal("100")) > 0) {
                    raw = new BigDecimal("100.0000");
                }
                rsi14 = raw;
            }
        }

        BigDecimal sma20 = null;
        if (count >= 20) {
            Num val = new SMAIndicator(closePrice, 20).getValue(endIndex);
            if (val != null && !val.isNaN()) {
                sma20 = val.bigDecimalValue().setScale(8, RoundingMode.HALF_EVEN);
            }
        }

        BigDecimal sma50 = null;
        if (count >= 50) {
            Num val = new SMAIndicator(closePrice, 50).getValue(endIndex);
            if (val != null && !val.isNaN()) {
                sma50 = val.bigDecimalValue().setScale(8, RoundingMode.HALF_EVEN);
            }
        }

        return new TechnicalSnapshot(rsi14, sma20, sma50);
    }
}
