package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.util.List;

/**
 * Hexagonal port isolating Ta4j (DecimalNum) technical series calculations outside radar/domain.
 */
public interface TechnicalSeriesPort {

    RsiSeriesResult calculateRsiSeries(List<OhlcvCandle> candlesAsc, int rsiPeriod, int maPeriod);

    BigDecimal calculateLatestSma(List<OhlcvCandle> candlesAsc, int period);

    BigDecimal calculateLatestEma(List<OhlcvCandle> candlesAsc, int period);

    MacdValues calculateLatestMacd(List<OhlcvCandle> candlesAsc, int shortPeriod, int longPeriod, int signalPeriod);

    BollingerSeriesResult calculateBollingerSeries(List<OhlcvCandle> candlesAsc, int period, BigDecimal multiplier);

    List<BigDecimal> calculateAtrSeries(List<OhlcvCandle> candlesAsc, int period);

    record RsiSeriesResult(
        List<BigDecimal> rsiValues,
        List<BigDecimal> rsiMaValues,
        BigDecimal latestRsi,
        BigDecimal latestRsiMa
    ) {}

    record MacdValues(
        BigDecimal macdLine,
        BigDecimal signalLine,
        BigDecimal histogram
    ) {}

    record BollingerSeriesResult(
        List<BigDecimal> upperValues,
        List<BigDecimal> middleValues,
        List<BigDecimal> lowerValues,
        BigDecimal latestUpper,
        BigDecimal latestMiddle,
        BigDecimal latestLower
    ) {}
}
