package com.cryptostocks.radar.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cryptostocks.radar.adapter.out.indicator.Ta4jDecimalIndicatorAdapter;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.BollingerSeriesResult;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.MacdValues;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.RsiSeriesResult;
import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.filter.RadarFilterValidationException;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator.RawCondition;
import com.cryptostocks.radar.domain.model.ClassicPivotLevels;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.service.AdaptiveDecimalPrecisionPolicy;
import com.cryptostocks.radar.domain.service.AttentionVolumeCalculator;
import com.cryptostocks.radar.domain.service.AttentionVolumeCalculator.AttentionVolumeResult;
import com.cryptostocks.radar.domain.service.BollingerPositionClassifier;
import com.cryptostocks.radar.domain.service.BollingerPositionClassifier.BollingerPositions;
import com.cryptostocks.radar.domain.service.BtcRelativeStrengthCalculator;
import com.cryptostocks.radar.domain.service.ClassicPivotPointsCalculator;
import com.cryptostocks.radar.domain.service.MacdStatusClassifier;
import com.cryptostocks.radar.domain.service.MovingAverageAlignmentCalculator;
import com.cryptostocks.radar.domain.service.RsiZoneClassifier;
import com.cryptostocks.radar.domain.service.StochasticCalculator;
import com.cryptostocks.radar.domain.service.StochasticCalculator.StochasticResult;
import com.cryptostocks.radar.domain.service.SupertrendDirectionResolver;
import com.cryptostocks.radar.domain.service.TrendMatrixClassifier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RadarDomainCalculatorsAndFilterTest {

    @Test
    @DisplayName("BTC x ALT relative strength computes exact compounded BigDecimal formula and handles BTC=0 and 1+r_btc<=0")
    void shouldCalculateBtcRelativeStrengthAndPerformance() {
        BtcRelativeStrengthCalculator calc = new BtcRelativeStrengthCalculator();

        // BTC itself is always 0.0000%
        assertThat(calc.calculateBtcRelativePct("BTC", new BigDecimal("5.0000"), new BigDecimal("5.0000")))
            .isEqualByComparingTo("0.0000");

        // Alt +21%, BTC +10% => ((1.21 / 1.10) - 1) * 100 = 10.0000%
        assertThat(calc.calculateBtcRelativePct("SOL", new BigDecimal("21.0000"), new BigDecimal("10.0000")))
            .isEqualByComparingTo("10.0000");

        // 1 + r_btc <= 0 => null
        assertThat(calc.calculateBtcRelativePct("ETH", new BigDecimal("5.0000"), new BigDecimal("-100.0000")))
            .isNull();

        // Performance with insufficient bars returns null
        List<BigDecimal> shortCloses = List.of(new BigDecimal("100"), new BigDecimal("110"));
        assertThat(calc.calculateReturnPct(shortCloses, 1)).isEqualByComparingTo("10.0000");
        assertThat(calc.calculateReturnPct(shortCloses, 7)).isNull();
    }

    @Test
    @DisplayName("RSI zone classifier enforces exact 30.0000 and 70.0000 inclusive NEUTRO boundaries")
    void shouldClassifyRsiExactBoundaries() {
        RsiZoneClassifier classifier = new RsiZoneClassifier();

        assertThat(classifier.classify(new BigDecimal("29.9999"))).isEqualTo(OscillatorZone.SOBREVENDIDO);
        assertThat(classifier.classify(new BigDecimal("30.0000"))).isEqualTo(OscillatorZone.NEUTRO);
        assertThat(classifier.classify(new BigDecimal("50.0000"))).isEqualTo(OscillatorZone.NEUTRO);
        assertThat(classifier.classify(new BigDecimal("70.0000"))).isEqualTo(OscillatorZone.NEUTRO);
        assertThat(classifier.classify(new BigDecimal("70.0001"))).isEqualTo(OscillatorZone.SOBRECOMPRADO);
        assertThat(classifier.classify(null)).isNull();
    }

    @Test
    @DisplayName("Stochastic Fast %K(14,1) and Slow %K(14,3) compute independently and handle H14 == L14 -> 50.0000")
    void shouldCalculateStochasticFastAndSlow() {
        StochasticCalculator calc = new StochasticCalculator();
        Instant base = Instant.parse("2026-10-01T00:00:00Z");

        // Flat bars: H14 == L14 => 50.0000
        List<OhlcvCandle> flat = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            BigDecimal px = new BigDecimal("1.00000000");
            flat.add(candle("USDT", RadarTimeframe.D1, base.plusSeconds(i * 86_400L), px, px, px, px));
        }
        StochasticResult flatResult = calc.calculate(flat);
        assertThat(flatResult.fastValue()).isEqualByComparingTo("50.0000");
        assertThat(flatResult.slowValue()).isEqualByComparingTo("50.0000");
        assertThat(flatResult.fastStatus()).isEqualTo(OscillatorZone.NEUTRO);
        assertThat(flatResult.slowStatus()).isEqualTo(OscillatorZone.NEUTRO);

        // Strong uptrend ending at high => fast > 80 SOBRECOMPRADO
        List<OhlcvCandle> rising = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            BigDecimal low = BigDecimal.valueOf(100 + i * 2L);
            BigDecimal high = BigDecimal.valueOf(105 + i * 2L);
            BigDecimal close = (i == 15) ? high : low.add(BigDecimal.ONE);
            rising.add(candle("BTC", RadarTimeframe.D1, base.plusSeconds(i * 86_400L), low, high, low, close));
        }
        StochasticResult risingRes = calc.calculate(rising);
        assertThat(risingRes.fastValue()).isEqualByComparingTo("100.0000");
        assertThat(risingRes.fastStatus()).isEqualTo(OscillatorZone.SOBRECOMPRADO);
        assertThat(risingRes.slowValue()).isNotNull();
    }

    @Test
    @DisplayName("Supertrend direction resolver preserves previousDirection on exact currentPrice == flipPrice tie")
    void shouldPreserveSupertrendDirectionOnExactTie() {
        SupertrendDirectionResolver resolver = new SupertrendDirectionResolver();
        BigDecimal flip = new BigDecimal("65000.00000000");

        assertThat(resolver.resolveDirection(new BigDecimal("65000.00000001"), flip, SupertrendDirection.BAIXA))
            .isEqualTo(SupertrendDirection.ALTA);
        assertThat(resolver.resolveDirection(new BigDecimal("64999.99999999"), flip, SupertrendDirection.ALTA))
            .isEqualTo(SupertrendDirection.BAIXA);
        assertThat(resolver.resolveDirection(new BigDecimal("65000.00000000"), flip, SupertrendDirection.BAIXA))
            .isEqualTo(SupertrendDirection.BAIXA);
        assertThat(resolver.resolveDirection(new BigDecimal("65000.00000000"), flip, SupertrendDirection.ALTA))
            .isEqualTo(SupertrendDirection.ALTA);
    }

    @Test
    @DisplayName("Attention Volume requires >= 12 daily bars and triggers strictly at ratio >= 2.0000")
    void shouldDetectAttentionVolumeAnomaly() {
        AttentionVolumeCalculator calc = new AttentionVolumeCalculator();

        // Only 11 bars -> insufficient
        List<BigDecimal> eleven = List.of(
            bd("100"), bd("101"), bd("102"), bd("103"), bd("104"),
            bd("105"), bd("106"), bd("107"), bd("108"), bd("109"), bd("110")
        );
        assertThat(calc.calculate(eleven).triggered()).isFalse();
        assertThat(calc.calculate(eleven).ratio()).isNull();

        // 10 prior days of ~1% move, today +5% move -> ratio ~5.0 >= 2.0 triggered POSITIVO
        List<BigDecimal> twelve = new ArrayList<>();
        BigDecimal px = new BigDecimal("100");
        twelve.add(px);
        for (int i = 0; i < 10; i++) {
            px = px.multiply(new BigDecimal("1.01"));
            twelve.add(px);
        }
        twelve.add(px.multiply(new BigDecimal("1.05")));

        AttentionVolumeResult res = calc.calculate(twelve);
        assertThat(res.triggered()).isTrue();
        assertThat(res.direction()).isEqualTo(SignedDirection.POSITIVO);
        assertThat(res.ratio()).isGreaterThanOrEqualTo(new BigDecimal("2.0000"));
    }

    @Test
    @DisplayName("Classic Daily Pivot Points enforce S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3 for both BTC and microcaps")
    void shouldCalculateClassicPivotPointsAndAdaptivePrecision() {
        ClassicPivotPointsCalculator pivotCalc = new ClassicPivotPointsCalculator();
        AdaptiveDecimalPrecisionPolicy precisionPolicy = new AdaptiveDecimalPrecisionPolicy();

        ClassicPivotLevels btcPivots = pivotCalc.calculate(
            new BigDecimal("70000.00"), new BigDecimal("66000.00"), new BigDecimal("68000.00")
        );
        assertThat(btcPivots.pivotPoint()).isEqualByComparingTo("68000.00000000");
        assertThat(btcPivots.support3()).isLessThanOrEqualTo(btcPivots.support2());
        assertThat(btcPivots.support2()).isLessThanOrEqualTo(btcPivots.support1());
        assertThat(btcPivots.support1()).isLessThanOrEqualTo(btcPivots.pivotPoint());
        assertThat(btcPivots.pivotPoint()).isLessThanOrEqualTo(btcPivots.resistance1());
        assertThat(btcPivots.resistance1()).isLessThanOrEqualTo(btcPivots.resistance2());
        assertThat(btcPivots.resistance2()).isLessThanOrEqualTo(btcPivots.resistance3());
        assertThat(precisionPolicy.resolveDecimalPlaces(new BigDecimal("68000.00"), btcPivots.support1(), btcPivots.resistance1()))
            .isEqualTo(2);

        // Microcap token < $0.0001
        ClassicPivotLevels microPivots = pivotCalc.calculate(
            new BigDecimal("0.00001300"), new BigDecimal("0.00001180"), new BigDecimal("0.00001234")
        );
        assertThat(microPivots.support3()).isLessThanOrEqualTo(microPivots.support2());
        assertThat(microPivots.resistance2()).isLessThanOrEqualTo(microPivots.resistance3());
        int microDecimals = precisionPolicy.resolveDecimalPlaces(
            new BigDecimal("0.00001234"),
            microPivots.support3(), microPivots.support2(), microPivots.support1(),
            microPivots.pivotPoint(), microPivots.resistance1()
        );
        assertThat(microDecimals).isBetween(4, 8);
    }

    @Test
    @DisplayName("TrendMatrixClassifier preserves cross-horizon divergence and formats PT-BR transitions")
    void shouldClassifyMultiHorizonTrendsAndTransitions() {
        TrendMatrixClassifier classifier = new TrendMatrixClassifier();

        TrendLevel shortBull = classifier.classifyShortTerm(
            RelativePosition.ACIMA, RelativePosition.ACIMA, SupertrendDirection.ALTA, new BigDecimal("68")
        );
        TrendLevel longBear = classifier.classifyLongTerm(
            RelativePosition.ABAIXO, SupertrendDirection.BAIXA, new BigDecimal("35"), new BigDecimal("-22.5")
        );
        assertThat(shortBull).isEqualTo(TrendLevel.ALTA_FORTE);
        assertThat(longBear).isEqualTo(TrendLevel.BAIXA_FORTE);

        String code = classifier.composeTransitionCode(TrendLevel.ALTA, TrendLevel.ALTA_FORTE);
        assertThat(code).isEqualTo("ALTA_TO_ALTA_FORTE");
        assertThat(TrendMatrixClassifier.formatTransitionLabelPtBr(code)).isEqualTo("Alta -> Alta Forte");
    }

    @Test
    @DisplayName("MACD, Bollinger, and Moving Average alignment classifiers handle boundary values cleanly")
    void shouldClassifyMacdBollingerAndMovingAverages() {
        MacdStatusClassifier macd = new MacdStatusClassifier();
        assertThat(macd.classify(bd("0.0002"), bd("0.0001"), null)).isEqualTo(SignedDirection.POSITIVO);
        assertThat(macd.classify(bd("0.0001"), bd("0.0001"), SignedDirection.POSITIVO)).isEqualTo(SignedDirection.POSITIVO);

        BollingerPositionClassifier bb = new BollingerPositionClassifier();
        BollingerPositions inside = bb.classify(bd("100"), bd("110"), bd("90"));
        assertThat(inside.upperPosition()).isEqualTo(RelativePosition.ABAIXO);
        assertThat(inside.lowerPosition()).isEqualTo(RelativePosition.ACIMA);

        MovingAverageAlignmentCalculator ma = new MovingAverageAlignmentCalculator();
        assertThat(ma.compareFastVsSlow(bd("105"), bd("100"))).isEqualTo(RelativePosition.ACIMA);
        assertThat(ma.compareFastVsSlow(bd("100"), bd("100"))).isEqualTo(RelativePosition.ABAIXO);
        assertThat(ma.compareFastVsSlow(bd("105"), null)).isNull();
    }

    @Test
    @DisplayName("RadarFilterValidator rejects SQLi & cross-view fields, detects AND contradictions, and maps SMA/EMA")
    void shouldValidateAntiSqliAndDetectContradictions() {
        RadarFilterValidator validator = new RadarFilterValidator();

        // SQLi in sort
        assertThatThrownBy(() -> validator.validateAndCompile(
            RadarViewKey.RSI, List.of(), false, null, "rank; DROP TABLE rd_asset_snapshot--",
            0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        )).isInstanceOf(RadarFilterValidationException.class);

        // Cross-view field (rsi4h used inside BTC_ALT)
        assertThatThrownBy(() -> validator.validateAndCompile(
            RadarViewKey.BTC_ALT,
            List.of(new RawCondition("rsi4h", FilterOperator.GTE, "45")),
            false, null, "rank,asc", 0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        )).isInstanceOf(RadarFilterValidationException.class);

        // Contradictory AND conditions (btcRel1d >= 10 AND btcRel1d < 0)
        FilterAst contradictory = validator.validateAndCompile(
            RadarViewKey.BTC_ALT,
            List.of(
                new RawCondition("btcRel1d", FilterOperator.GTE, "10"),
                new RawCondition("btcRel1d", FilterOperator.LT, "0")
            ),
            false, null, "rank,asc", 0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        );
        assertThat(contradictory.contradictory()).isTrue();

        // Moving averages SMA vs EMA property resolution
        FilterAst smaAst = validator.validateAndCompile(
            RadarViewKey.MOVING_AVERAGES,
            List.of(new RawCondition("ma9Vs50", FilterOperator.EQ, "ACIMA")),
            false, null, "ma9Vs50,asc", 0, 50, MovingAverageType.SMA, false, BigDecimal.ONE
        );
        assertThat(smaAst.contradictory()).isFalse();
        assertThat(smaAst.conditions().get(0).field().resolveEntityProperty(MovingAverageType.SMA))
            .isEqualTo("sma9Vs50");
        assertThat(smaAst.conditions().get(0).field().resolveEntityProperty(MovingAverageType.EMA))
            .isEqualTo("ema9Vs50");
    }

    @Test
    @DisplayName("Ta4jDecimalIndicatorAdapter computes RSI, SMA, EMA, MACD, Bollinger, and ATR with pure DecimalNum")
    void shouldComputeTa4jIndicatorsWithDecimalNum() {
        Ta4jDecimalIndicatorAdapter adapter = new Ta4jDecimalIndicatorAdapter();
        Instant base = Instant.parse("2026-06-01T00:00:00Z");
        List<OhlcvCandle> candles = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            BigDecimal close = new BigDecimal("100").add(BigDecimal.valueOf(i * 2L))
                .add(i % 3 == 0 ? new BigDecimal("1.5") : BigDecimal.ZERO);
            BigDecimal open = close.subtract(BigDecimal.ONE);
            BigDecimal high = close.add(new BigDecimal("2"));
            BigDecimal low = open.subtract(new BigDecimal("2"));
            candles.add(candle("BTC", RadarTimeframe.D1, base.plusSeconds(i * 86_400L), open, high, low, close));
        }

        RsiSeriesResult rsi = adapter.calculateRsiSeries(candles, 14, 14);
        assertThat(rsi.latestRsi()).isNotNull().isBetween(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(rsi.latestRsiMa()).isNotNull().isBetween(BigDecimal.ZERO, new BigDecimal("100"));

        BigDecimal sma20 = adapter.calculateLatestSma(candles, 20);
        BigDecimal ema20 = adapter.calculateLatestEma(candles, 20);
        assertThat(sma20).isPositive();
        assertThat(ema20).isPositive();

        MacdValues macd = adapter.calculateLatestMacd(candles, 12, 26, 9);
        assertThat(macd.macdLine()).isNotNull();
        assertThat(macd.signalLine()).isNotNull();
        assertThat(macd.histogram()).isEqualByComparingTo(macd.macdLine().subtract(macd.signalLine()));

        BollingerSeriesResult bb = adapter.calculateBollingerSeries(candles, 20, new BigDecimal("2"));
        assertThat(bb.latestLower()).isLessThan(bb.latestMiddle());
        assertThat(bb.latestMiddle()).isLessThan(bb.latestUpper());

        List<BigDecimal> atr = adapter.calculateAtrSeries(candles, 10);
        assertThat(atr).hasSize(60);
        assertThat(atr.get(59)).isPositive();
    }

    private static BigDecimal bd(String raw) {
        return new BigDecimal(raw);
    }

    private static OhlcvCandle candle(
        String symbol,
        RadarTimeframe tf,
        Instant openTime,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close
    ) {
        return new OhlcvCandle(
            symbol, tf, openTime, openTime.plus(tf.duration()),
            open, high, low, close,
            new BigDecimal("1000"), new BigDecimal("100000"),
            true, "BINANCE", openTime.plus(tf.duration())
        );
    }
}
