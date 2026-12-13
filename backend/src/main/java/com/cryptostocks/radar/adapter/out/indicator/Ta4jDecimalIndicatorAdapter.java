package com.cryptostocks.radar.adapter.out.indicator;

import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseBarSeriesBuilder;
import org.ta4j.core.indicators.ATRIndicator;
import org.ta4j.core.indicators.MACDIndicator;
import org.ta4j.core.indicators.RSIIndicator;
import org.ta4j.core.indicators.averages.EMAIndicator;
import org.ta4j.core.indicators.averages.SMAIndicator;
import org.ta4j.core.indicators.bollinger.BollingerBandsLowerIndicator;
import org.ta4j.core.indicators.bollinger.BollingerBandsMiddleIndicator;
import org.ta4j.core.indicators.bollinger.BollingerBandsUpperIndicator;
import org.ta4j.core.indicators.helpers.ClosePriceIndicator;
import org.ta4j.core.indicators.statistics.StandardDeviationIndicator;
import org.ta4j.core.num.DecimalNumFactory;
import org.ta4j.core.num.Num;
import org.ta4j.core.num.NumFactory;

/**
 * Hexagonal technical series adapter backed by Ta4j 0.29.0 strictly using
 * {@link DecimalNumFactory} with {@code MathContext(20, HALF_EVEN)}.
 * Zero DoubleNum and zero binary floating-point types.
 */
@Component
public class Ta4jDecimalIndicatorAdapter implements TechnicalSeriesPort {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final NumFactory DECIMAL_FACTORY = DecimalNumFactory.getInstance(MC);

    @Override
    public RsiSeriesResult calculateRsiSeries(List<OhlcvCandle> candlesAsc, int rsiPeriod, int maPeriod) {
        if (candlesAsc == null || candlesAsc.isEmpty()) {
            return new RsiSeriesResult(List.of(), List.of(), null, null);
        }
        int size = candlesAsc.size();
        List<BigDecimal> rsiList = new ArrayList<>(size);
        List<BigDecimal> rsiMaList = new ArrayList<>(size);
        if (size <= rsiPeriod) {
            for (int i = 0; i < size; i++) {
                rsiList.add(null);
                rsiMaList.add(null);
            }
            return new RsiSeriesResult(rsiList, rsiMaList, null, null);
        }

        BarSeries series = buildSeries(candlesAsc);
        ClosePriceIndicator closePrice = new ClosePriceIndicator(series);
        RSIIndicator rsi = new RSIIndicator(closePrice, rsiPeriod);
        SMAIndicator rsiMa = new SMAIndicator(rsi, maPeriod);

        int maReadyIndex = rsiPeriod + maPeriod - 1;
        for (int i = 0; i < size; i++) {
            if (i < rsiPeriod) {
                rsiList.add(null);
                rsiMaList.add(null);
            } else {
                BigDecimal rsiVal = toScaledBigDecimal(rsi.getValue(i), 4);
                rsiList.add(rsiVal);
                if (i >= maReadyIndex) {
                    rsiMaList.add(toScaledBigDecimal(rsiMa.getValue(i), 4));
                } else {
                    rsiMaList.add(null);
                }
            }
        }

        BigDecimal latestRsi = rsiList.get(size - 1);
        BigDecimal latestRsiMa = rsiMaList.get(size - 1);
        return new RsiSeriesResult(rsiList, rsiMaList, latestRsi, latestRsiMa);
    }

    @Override
    public BigDecimal calculateLatestSma(List<OhlcvCandle> candlesAsc, int period) {
        if (candlesAsc == null || candlesAsc.size() < period || period <= 0) {
            return null;
        }
        BarSeries series = buildSeries(candlesAsc);
        ClosePriceIndicator close = new ClosePriceIndicator(series);
        SMAIndicator sma = new SMAIndicator(close, period);
        return toScaledBigDecimal(sma.getValue(series.getEndIndex()), 8);
    }

    @Override
    public BigDecimal calculateLatestEma(List<OhlcvCandle> candlesAsc, int period) {
        if (candlesAsc == null || candlesAsc.size() < period || period <= 0) {
            return null;
        }
        BarSeries series = buildSeries(candlesAsc);
        ClosePriceIndicator close = new ClosePriceIndicator(series);
        EMAIndicator ema = new EMAIndicator(close, period);
        return toScaledBigDecimal(ema.getValue(series.getEndIndex()), 8);
    }

    @Override
    public MacdValues calculateLatestMacd(
        List<OhlcvCandle> candlesAsc,
        int shortPeriod,
        int longPeriod,
        int signalPeriod
    ) {
        int minBars = longPeriod + signalPeriod;
        if (candlesAsc == null || candlesAsc.size() < minBars) {
            return new MacdValues(null, null, null);
        }
        BarSeries series = buildSeries(candlesAsc);
        ClosePriceIndicator close = new ClosePriceIndicator(series);
        MACDIndicator macd = new MACDIndicator(close, shortPeriod, longPeriod);
        EMAIndicator signal = new EMAIndicator(macd, signalPeriod);

        int end = series.getEndIndex();
        BigDecimal macdLine = toScaledBigDecimal(macd.getValue(end), 8);
        BigDecimal signalLine = toScaledBigDecimal(signal.getValue(end), 8);
        if (macdLine == null || signalLine == null) {
            return new MacdValues(null, null, null);
        }
        BigDecimal histogram = macdLine.subtract(signalLine, MC).setScale(8, RoundingMode.HALF_EVEN);
        return new MacdValues(macdLine, signalLine, histogram);
    }

    @Override
    public BollingerSeriesResult calculateBollingerSeries(
        List<OhlcvCandle> candlesAsc,
        int period,
        BigDecimal multiplier
    ) {
        if (candlesAsc == null || candlesAsc.isEmpty()) {
            return new BollingerSeriesResult(List.of(), List.of(), List.of(), null, null, null);
        }
        int size = candlesAsc.size();
        List<BigDecimal> upperList = new ArrayList<>(size);
        List<BigDecimal> middleList = new ArrayList<>(size);
        List<BigDecimal> lowerList = new ArrayList<>(size);

        if (size < period) {
            for (int i = 0; i < size; i++) {
                upperList.add(null);
                middleList.add(null);
                lowerList.add(null);
            }
            return new BollingerSeriesResult(upperList, middleList, lowerList, null, null, null);
        }

        BarSeries series = buildSeries(candlesAsc);
        ClosePriceIndicator close = new ClosePriceIndicator(series);
        SMAIndicator sma = new SMAIndicator(close, period);
        StandardDeviationIndicator sd = new StandardDeviationIndicator(close, period);
        Num k = DECIMAL_FACTORY.numOf(multiplier != null ? multiplier : new BigDecimal("2"));

        BollingerBandsMiddleIndicator middle = new BollingerBandsMiddleIndicator(sma);
        BollingerBandsUpperIndicator upper = new BollingerBandsUpperIndicator(middle, sd, k);
        BollingerBandsLowerIndicator lower = new BollingerBandsLowerIndicator(middle, sd, k);

        for (int i = 0; i < size; i++) {
            if (i < period - 1) {
                upperList.add(null);
                middleList.add(null);
                lowerList.add(null);
            } else {
                upperList.add(toScaledBigDecimal(upper.getValue(i), 8));
                middleList.add(toScaledBigDecimal(middle.getValue(i), 8));
                lowerList.add(toScaledBigDecimal(lower.getValue(i), 8));
            }
        }
        return new BollingerSeriesResult(
            upperList,
            middleList,
            lowerList,
            upperList.get(size - 1),
            middleList.get(size - 1),
            lowerList.get(size - 1)
        );
    }

    @Override
    public List<BigDecimal> calculateAtrSeries(List<OhlcvCandle> candlesAsc, int period) {
        if (candlesAsc == null || candlesAsc.isEmpty()) {
            return List.of();
        }
        int size = candlesAsc.size();
        List<BigDecimal> out = new ArrayList<>(size);
        if (size < period) {
            for (int i = 0; i < size; i++) {
                out.add(null);
            }
            return out;
        }
        BarSeries series = buildSeries(candlesAsc);
        ATRIndicator atr = new ATRIndicator(series, period);
        for (int i = 0; i < size; i++) {
            if (i < period - 1) {
                out.add(null);
            } else {
                out.add(toScaledBigDecimal(atr.getValue(i), 8));
            }
        }
        return out;
    }

    private BarSeries buildSeries(List<OhlcvCandle> candlesAsc) {
        OhlcvCandle first = candlesAsc.get(0);
        BarSeries series = new BaseBarSeriesBuilder()
            .withName(first.symbol() + "-" + first.timeframe().code())
            .withNumFactory(DECIMAL_FACTORY)
            .build();
        Duration period = first.timeframe().duration();
        for (OhlcvCandle c : candlesAsc) {
            series.barBuilder()
                .timePeriod(period)
                .endTime(c.closeTime())
                .openPrice(DECIMAL_FACTORY.numOf(c.openPrice()))
                .highPrice(DECIMAL_FACTORY.numOf(c.highPrice()))
                .lowPrice(DECIMAL_FACTORY.numOf(c.lowPrice()))
                .closePrice(DECIMAL_FACTORY.numOf(c.closePrice()))
                .volume(DECIMAL_FACTORY.numOf(c.volumeBase()))
                .add();
        }
        return series;
    }

    private BigDecimal toScaledBigDecimal(Num num, int scale) {
        if (num == null || num.isNaN()) {
            return null;
        }
        BigDecimal bd = num.bigDecimalValue();
        return bd == null ? null : bd.setScale(scale, RoundingMode.HALF_EVEN);
    }
}
