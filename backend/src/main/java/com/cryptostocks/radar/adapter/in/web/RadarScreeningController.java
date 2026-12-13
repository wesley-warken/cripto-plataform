package com.cryptostocks.radar.adapter.in.web;

import com.cryptostocks.radar.adapter.in.web.dto.BaseFilterConditionDto;
import com.cryptostocks.radar.adapter.in.web.dto.BaseRadarQueryRequest;
import com.cryptostocks.radar.adapter.in.web.dto.BaseRadarQueryRequest.AttentionVolumeQueryRequest;
import com.cryptostocks.radar.adapter.in.web.dto.BaseRadarQueryRequest.MovingAveragesQueryRequest;
import com.cryptostocks.radar.adapter.in.web.dto.RadarPageResponse;
import com.cryptostocks.radar.adapter.in.web.dto.RadarPageResponse.MovingAveragesPageResponse;
import com.cryptostocks.radar.adapter.in.web.dto.RadarPageResponse.SupportResistancePageResponse;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.AttentionVolumeRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.BollingerRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.BtcAltRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.MacdRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.MovingAveragesRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.PerformanceRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.RsiRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.StochasticRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.SupertrendRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.SupportResistanceRow;
import com.cryptostocks.radar.adapter.in.web.dto.RadarViewRows.TrendsRow;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarQueryCommand;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarQueryResult;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator.RawCondition;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.service.TrendMatrixClassifier;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.function.BiFunction;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes all 11 canonical per-view POST screening endpoints defined in contracts/openapi.yaml.
 * Every endpoint enforces strict AND whitelist filtering, NULLS LAST sorting, FX projection,
 * and DecimalString serialization (zero double/float, zero @Entity exposure).
 */
@RestController
@RequestMapping("/api/v1/radar")
public class RadarScreeningController {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final String PIVOT_METHOD = "CLASSIC_DAILY_PIVOT_POINTS";

    private final QueryRadarViewUseCase queryUseCase;

    public RadarScreeningController(QueryRadarViewUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @PostMapping("/btc-alt/query")
    public RadarPageResponse<BtcAltRow> queryBtcAlt(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.BTC_ALT, req));
        return toPage(res, (s, fav) -> new BtcAltRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            dec(s.btcRel1h()), dec(s.btcRel1d()), dec(s.btcRel7d()), dec(s.btcRel30d()), dec(s.btcRel120d())
        ));
    }

    @PostMapping("/performance/query")
    public RadarPageResponse<PerformanceRow> queryPerformance(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.PERFORMANCE, req));
        return toPage(res, (s, fav) -> new PerformanceRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            dec(s.perf1d()), dec(s.perf1w()), dec(s.perf1m()), dec(s.perf3m()), dec(s.perf6m()), dec(s.perf1y()),
            s.trendShortTerm()
        ));
    }

    @PostMapping("/trends/query")
    public RadarPageResponse<TrendsRow> queryTrends(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.TRENDS, req));
        return toPage(res, (s, fav) -> new TrendsRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            s.trendShortTerm(), s.trendShortTransition(),
            TrendMatrixClassifier.formatTransitionLabelPtBr(s.trendShortTransition()),
            s.trendMediumTerm(), s.trendMediumTransition(),
            TrendMatrixClassifier.formatTransitionLabelPtBr(s.trendMediumTransition()),
            s.trendLongTerm(), s.trendLongTransition(),
            TrendMatrixClassifier.formatTransitionLabelPtBr(s.trendLongTransition())
        ));
    }

    @PostMapping("/rsi/query")
    public RadarPageResponse<RsiRow> queryRsi(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.RSI, req));
        return toPage(res, (s, fav) -> new RsiRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            dec(s.rsi1h()), s.rsi1hZone(), dec(s.rsiMa1h()),
            dec(s.rsi4h()), s.rsi4hZone(), dec(s.rsiMa4h()),
            dec(s.rsi1d()), s.rsi1dZone(), dec(s.rsiMa1d()),
            dec(s.rsi1w()), s.rsi1wZone(), dec(s.rsiMa1w())
        ));
    }

    @PostMapping("/stochastic/query")
    public RadarPageResponse<StochasticRow> queryStochastic(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.STOCHASTIC, req));
        return toPage(res, (s, fav) -> new StochasticRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            dec(s.stochFastValue()), s.stochFastStatus(),
            dec(s.stochSlowValue()), s.stochSlowStatus()
        ));
    }

    @PostMapping("/supertrend/query")
    public RadarPageResponse<SupertrendRow> querySupertrend(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.SUPERTREND, req));
        return toPage(res, (s, fav) -> new SupertrendRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            s.supertrend1hDir(), money(s.supertrend1hFlipPrice(), res.usdToDisplayRate()),
            s.supertrend4hDir(), money(s.supertrend4hFlipPrice(), res.usdToDisplayRate()),
            s.supertrend1dDir(), money(s.supertrend1dFlipPrice(), res.usdToDisplayRate()),
            s.supertrend1wDir(), money(s.supertrend1wFlipPrice(), res.usdToDisplayRate())
        ));
    }

    @PostMapping("/attention-volume/query")
    public RadarPageResponse<AttentionVolumeRow> queryAttentionVolume(
        @Valid @RequestBody(required = false) AttentionVolumeQueryRequest req
    ) {
        RadarQueryCommand cmd = new RadarQueryCommand(
            RadarViewKey.ATTENTION_VOLUME,
            req != null ? toRawConditions(req.conditions()) : List.of(),
            req != null && Boolean.TRUE.equals(req.favoritesOnly()),
            req != null ? req.search() : null,
            req != null ? req.currency() : null,
            req != null ? req.sort() : null,
            req != null && req.page() != null ? req.page() : 0,
            req != null && req.size() != null ? req.size() : 50,
            MovingAverageType.EMA,
            req == null || req.onlyTriggered() == null || req.onlyTriggered()
        );
        RadarQueryResult res = queryUseCase.queryView(cmd);
        return toPage(res, (s, fav) -> new AttentionVolumeRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            dec(s.dailySignedChangePct()), dec(s.dailyAbsChangePct()), dec(s.avg10dAbsChangePct()),
            dec(s.attentionVolumeRatio()), s.attentionVolumeTriggered(), s.attentionVolumeDirection()
        ));
    }

    @PostMapping("/macd/query")
    public RadarPageResponse<MacdRow> queryMacd(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.MACD, req));
        return toPage(res, (s, fav) -> new MacdRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            s.macdStatus(), dec(s.macdLine()), dec(s.macdSignalLine()), dec(s.macdHistogram())
        ));
    }

    @PostMapping("/bollinger/query")
    public RadarPageResponse<BollingerRow> queryBollinger(@Valid @RequestBody(required = false) BaseRadarQueryRequest req) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.BOLLINGER, req));
        return toPage(res, (s, fav) -> new BollingerRow(
            s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
            money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
            s.bbUpperPosition(), s.bbLowerPosition(),
            money(s.bbUpperPrice(), res.usdToDisplayRate()),
            money(s.bbMiddlePrice(), res.usdToDisplayRate()),
            money(s.bbLowerPrice(), res.usdToDisplayRate())
        ));
    }

    @PostMapping("/moving-averages/query")
    public MovingAveragesPageResponse queryMovingAverages(
        @Valid @RequestBody(required = false) MovingAveragesQueryRequest req
    ) {
        MovingAverageType maType = (req != null && req.maType() != null) ? req.maType() : MovingAverageType.EMA;
        RadarQueryCommand cmd = new RadarQueryCommand(
            RadarViewKey.MOVING_AVERAGES,
            req != null ? toRawConditions(req.conditions()) : List.of(),
            req != null && Boolean.TRUE.equals(req.favoritesOnly()),
            req != null ? req.search() : null,
            req != null ? req.currency() : null,
            req != null ? req.sort() : null,
            req != null && req.page() != null ? req.page() : 0,
            req != null && req.size() != null ? req.size() : 50,
            maType,
            false
        );
        RadarQueryResult res = queryUseCase.queryView(cmd);
        List<MovingAveragesRow> rows = res.items().stream()
            .map(s -> {
                boolean fav = res.favoriteSymbols().contains(s.symbol());
                boolean isSma = maType == MovingAverageType.SMA;
                return new MovingAveragesRow(
                    s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(), fav,
                    money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
                    maType,
                    isSma ? s.sma9Vs12() : s.ema9Vs12(),
                    isSma ? s.sma9Vs26() : s.ema9Vs26(),
                    isSma ? s.sma9Vs50() : s.ema9Vs50(),
                    isSma ? s.sma9Vs100() : s.ema9Vs100(),
                    s.ema12Vs501h(),
                    s.ema12Vs504h(),
                    s.ema12Vs501d()
                );
            })
            .toList();

        return new MovingAveragesPageResponse(
            res.page(), res.size(), res.totalElements(), res.totalPages(),
            res.asOf(), res.stale(), res.dataStatus(), res.currency(),
            res.favoritesOnly(), res.activeConditionsCount(),
            res.contradictoryFiltersDetected(), res.emptyReason(),
            res.nonAdvisoryNotice(), maType, rows
        );
    }

    @PostMapping("/support-resistance/query")
    public SupportResistancePageResponse querySupportResistance(
        @Valid @RequestBody(required = false) BaseRadarQueryRequest req
    ) {
        RadarQueryResult res = queryUseCase.queryView(toCommand(RadarViewKey.SUPPORT_RESISTANCE, req));
        List<SupportResistanceRow> rows = res.items().stream()
            .map(s -> new SupportResistanceRow(
                s.symbol(), s.name(), s.marketCapRank(), s.isStablecoin(),
                res.favoriteSymbols().contains(s.symbol()),
                money(s.currentPriceUsd(), res.usdToDisplayRate()), s.priceDecimalPlaces(), s.dataStatus(),
                money(s.pivotPoint(), res.usdToDisplayRate()),
                money(s.support1(), res.usdToDisplayRate()),
                money(s.support2(), res.usdToDisplayRate()),
                money(s.support3(), res.usdToDisplayRate()),
                money(s.resistance1(), res.usdToDisplayRate()),
                money(s.resistance2(), res.usdToDisplayRate()),
                money(s.resistance3(), res.usdToDisplayRate())
            ))
            .toList();

        return new SupportResistancePageResponse(
            res.page(), res.size(), res.totalElements(), res.totalPages(),
            res.asOf(), res.stale(), res.dataStatus(), res.currency(),
            res.favoritesOnly(), res.activeConditionsCount(),
            res.contradictoryFiltersDetected(), res.emptyReason(),
            res.nonAdvisoryNotice(), PIVOT_METHOD, rows
        );
    }

    private RadarQueryCommand toCommand(RadarViewKey viewKey, BaseRadarQueryRequest req) {
        return new RadarQueryCommand(
            viewKey,
            req != null ? toRawConditions(req.conditions()) : List.of(),
            req != null && Boolean.TRUE.equals(req.favoritesOnly()),
            req != null ? req.search() : null,
            req != null ? req.currency() : null,
            req != null ? req.sort() : null,
            req != null && req.page() != null ? req.page() : 0,
            req != null && req.size() != null ? req.size() : 50,
            MovingAverageType.EMA,
            false
        );
    }

    private List<RawCondition> toRawConditions(List<BaseFilterConditionDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }
        return dtos.stream()
            .map(d -> new RawCondition(d.field(), d.operator(), d.value()))
            .toList();
    }

    private <T> RadarPageResponse<T> toPage(
        RadarQueryResult res,
        BiFunction<AssetTechnicalSnapshot, Boolean, T> rowMapper
    ) {
        List<T> items = res.items().stream()
            .map(s -> rowMapper.apply(s, res.favoriteSymbols().contains(s.symbol())))
            .toList();
        return new RadarPageResponse<>(
            res.page(), res.size(), res.totalElements(), res.totalPages(),
            res.asOf(), res.stale(), res.dataStatus(), res.currency(),
            res.favoritesOnly(), res.activeConditionsCount(),
            res.contradictoryFiltersDetected(), res.emptyReason(),
            res.nonAdvisoryNotice(), items
        );
    }

    private String money(BigDecimal usdValue, BigDecimal fxRate) {
        if (usdValue == null) {
            return null;
        }
        if (fxRate == null || fxRate.compareTo(BigDecimal.ONE) == 0) {
            return usdValue.toPlainString();
        }
        return usdValue.multiply(fxRate, MC).setScale(8, RoundingMode.HALF_EVEN).toPlainString();
    }

    private String dec(BigDecimal value) {
        return value != null ? value.toPlainString() : null;
    }
}
