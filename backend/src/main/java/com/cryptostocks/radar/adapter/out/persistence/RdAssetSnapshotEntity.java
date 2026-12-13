package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rd_asset_snapshot")
public class RdAssetSnapshotEntity {

    @Id
    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "name", length = 120, nullable = false)
    private String name;

    @Column(name = "is_stablecoin", nullable = false)
    private boolean stablecoin;

    @Column(name = "market_cap_rank", nullable = false)
    private int marketCapRank;

    @Column(name = "current_price_usd", precision = 20, scale = 8, nullable = false)
    private BigDecimal currentPriceUsd;

    @Column(name = "market_cap_usd", precision = 28, scale = 8, nullable = false)
    private BigDecimal marketCapUsd;

    @Column(name = "volume_24h_usd", precision = 28, scale = 8, nullable = false)
    private BigDecimal volume24hUsd;

    @Column(name = "price_decimal_places", nullable = false)
    private short priceDecimalPlaces;

    @Column(name = "data_status", length = 16, nullable = false)
    private String dataStatus;

    @Column(name = "as_of", nullable = false)
    private Instant asOf;

    // Block B
    @Column(name = "btc_rel_1h", precision = 12, scale = 4) private BigDecimal btcRel1h;
    @Column(name = "btc_rel_1d", precision = 12, scale = 4) private BigDecimal btcRel1d;
    @Column(name = "btc_rel_7d", precision = 12, scale = 4) private BigDecimal btcRel7d;
    @Column(name = "btc_rel_30d", precision = 12, scale = 4) private BigDecimal btcRel30d;
    @Column(name = "btc_rel_120d", precision = 12, scale = 4) private BigDecimal btcRel120d;
    @Column(name = "price_change_1h_pct", precision = 12, scale = 4) private BigDecimal priceChange1hPct;
    @Column(name = "price_change_4h_pct", precision = 12, scale = 4) private BigDecimal priceChange4hPct;
    @Column(name = "perf_1d", precision = 12, scale = 4) private BigDecimal perf1d;
    @Column(name = "perf_1w", precision = 12, scale = 4) private BigDecimal perf1w;
    @Column(name = "perf_1m", precision = 12, scale = 4) private BigDecimal perf1m;
    @Column(name = "perf_3m", precision = 12, scale = 4) private BigDecimal perf3m;
    @Column(name = "perf_6m", precision = 12, scale = 4) private BigDecimal perf6m;
    @Column(name = "perf_1y", precision = 12, scale = 4) private BigDecimal perf1y;

    // Block C
    @Column(name = "trend_1h", length = 16) private String trend1h;
    @Column(name = "trend_1h_prev", length = 16) private String trend1hPrev;
    @Column(name = "trend_1h_transition", length = 40) private String trend1hTransition;
    @Column(name = "trend_short_term", length = 16) private String trendShortTerm;
    @Column(name = "trend_medium_term", length = 16) private String trendMediumTerm;
    @Column(name = "trend_long_term", length = 16) private String trendLongTerm;
    @Column(name = "trend_short_prev", length = 16) private String trendShortPrev;
    @Column(name = "trend_medium_prev", length = 16) private String trendMediumPrev;
    @Column(name = "trend_long_prev", length = 16) private String trendLongPrev;
    @Column(name = "trend_short_transition", length = 40) private String trendShortTransition;
    @Column(name = "trend_medium_transition", length = 40) private String trendMediumTransition;
    @Column(name = "trend_long_transition", length = 40) private String trendLongTransition;

    // Block D
    @Column(name = "rsi_1h", precision = 8, scale = 4) private BigDecimal rsi1h;
    @Column(name = "rsi_ma_1h", precision = 8, scale = 4) private BigDecimal rsiMa1h;
    @Column(name = "rsi_4h", precision = 8, scale = 4) private BigDecimal rsi4h;
    @Column(name = "rsi_ma_4h", precision = 8, scale = 4) private BigDecimal rsiMa4h;
    @Column(name = "rsi_1d", precision = 8, scale = 4) private BigDecimal rsi1d;
    @Column(name = "rsi_ma_1d", precision = 8, scale = 4) private BigDecimal rsiMa1d;
    @Column(name = "rsi_1w", precision = 8, scale = 4) private BigDecimal rsi1w;
    @Column(name = "rsi_ma_1w", precision = 8, scale = 4) private BigDecimal rsiMa1w;
    @Column(name = "rsi_1h_zone", length = 16) private String rsi1hZone;
    @Column(name = "rsi_4h_zone", length = 16) private String rsi4hZone;
    @Column(name = "rsi_1d_zone", length = 16) private String rsi1dZone;
    @Column(name = "rsi_1w_zone", length = 16) private String rsi1wZone;
    @Column(name = "stoch_fast_value", precision = 8, scale = 4) private BigDecimal stochFastValue;
    @Column(name = "stoch_slow_value", precision = 8, scale = 4) private BigDecimal stochSlowValue;
    @Column(name = "stoch_fast_status", length = 16) private String stochFastStatus;
    @Column(name = "stoch_slow_status", length = 16) private String stochSlowStatus;

    // Block E
    @Column(name = "supertrend_1h_dir", length = 8) private String supertrend1hDir;
    @Column(name = "supertrend_4h_dir", length = 8) private String supertrend4hDir;
    @Column(name = "supertrend_1d_dir", length = 8) private String supertrend1dDir;
    @Column(name = "supertrend_1w_dir", length = 8) private String supertrend1wDir;
    @Column(name = "supertrend_1h_flip_price", precision = 20, scale = 8) private BigDecimal supertrend1hFlipPrice;
    @Column(name = "supertrend_4h_flip_price", precision = 20, scale = 8) private BigDecimal supertrend4hFlipPrice;
    @Column(name = "supertrend_1d_flip_price", precision = 20, scale = 8) private BigDecimal supertrend1dFlipPrice;
    @Column(name = "supertrend_1w_flip_price", precision = 20, scale = 8) private BigDecimal supertrend1wFlipPrice;
    @Column(name = "daily_signed_change_pct", precision = 12, scale = 4) private BigDecimal dailySignedChangePct;
    @Column(name = "daily_abs_change_pct", precision = 12, scale = 4) private BigDecimal dailyAbsChangePct;
    @Column(name = "avg_10d_abs_change_pct", precision = 12, scale = 4) private BigDecimal avg10dAbsChangePct;
    @Column(name = "attention_volume_ratio", precision = 12, scale = 4) private BigDecimal attentionVolumeRatio;
    @Column(name = "attention_volume_triggered", nullable = false) private boolean attentionVolumeTriggered;
    @Column(name = "attention_volume_direction", length = 12) private String attentionVolumeDirection;
    @Column(name = "macd_line", precision = 20, scale = 8) private BigDecimal macdLine;
    @Column(name = "macd_signal_line", precision = 20, scale = 8) private BigDecimal macdSignalLine;
    @Column(name = "macd_histogram", precision = 20, scale = 8) private BigDecimal macdHistogram;
    @Column(name = "macd_status", length = 12) private String macdStatus;
    @Column(name = "bb_upper_price", precision = 20, scale = 8) private BigDecimal bbUpperPrice;
    @Column(name = "bb_middle_price", precision = 20, scale = 8) private BigDecimal bbMiddlePrice;
    @Column(name = "bb_lower_price", precision = 20, scale = 8) private BigDecimal bbLowerPrice;
    @Column(name = "bb_upper_position", length = 8) private String bbUpperPosition;
    @Column(name = "bb_lower_position", length = 8) private String bbLowerPosition;

    // Block F
    @Column(name = "sma_9_vs_12", length = 8) private String sma9Vs12;
    @Column(name = "sma_9_vs_26", length = 8) private String sma9Vs26;
    @Column(name = "sma_9_vs_50", length = 8) private String sma9Vs50;
    @Column(name = "sma_9_vs_100", length = 8) private String sma9Vs100;
    @Column(name = "ema_9_vs_12", length = 8) private String ema9Vs12;
    @Column(name = "ema_9_vs_26", length = 8) private String ema9Vs26;
    @Column(name = "ema_9_vs_50", length = 8) private String ema9Vs50;
    @Column(name = "ema_9_vs_100", length = 8) private String ema9Vs100;
    @Column(name = "ema_12_vs_50_1h", length = 8) private String ema12Vs501h;
    @Column(name = "ema_12_vs_50_4h", length = 8) private String ema12Vs504h;
    @Column(name = "ema_12_vs_50_1d", length = 8) private String ema12Vs501d;
    @Column(name = "pivot_point", precision = 20, scale = 8) private BigDecimal pivotPoint;
    @Column(name = "support_1", precision = 20, scale = 8) private BigDecimal support1;
    @Column(name = "support_2", precision = 20, scale = 8) private BigDecimal support2;
    @Column(name = "support_3", precision = 20, scale = 8) private BigDecimal support3;
    @Column(name = "resistance_1", precision = 20, scale = 8) private BigDecimal resistance1;
    @Column(name = "resistance_2", precision = 20, scale = 8) private BigDecimal resistance2;
    @Column(name = "resistance_3", precision = 20, scale = 8) private BigDecimal resistance3;

    public RdAssetSnapshotEntity() {}

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public UUID getCycleId() { return cycleId; }
    public void setCycleId(UUID cycleId) { this.cycleId = cycleId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isStablecoin() { return stablecoin; }
    public void setStablecoin(boolean stablecoin) { this.stablecoin = stablecoin; }
    public int getMarketCapRank() { return marketCapRank; }
    public void setMarketCapRank(int marketCapRank) { this.marketCapRank = marketCapRank; }
    public BigDecimal getCurrentPriceUsd() { return currentPriceUsd; }
    public void setCurrentPriceUsd(BigDecimal currentPriceUsd) { this.currentPriceUsd = currentPriceUsd; }
    public BigDecimal getMarketCapUsd() { return marketCapUsd; }
    public void setMarketCapUsd(BigDecimal marketCapUsd) { this.marketCapUsd = marketCapUsd; }
    public BigDecimal getVolume24hUsd() { return volume24hUsd; }
    public void setVolume24hUsd(BigDecimal volume24hUsd) { this.volume24hUsd = volume24hUsd; }
    public short getPriceDecimalPlaces() { return priceDecimalPlaces; }
    public void setPriceDecimalPlaces(short priceDecimalPlaces) { this.priceDecimalPlaces = priceDecimalPlaces; }
    public String getDataStatus() { return dataStatus; }
    public void setDataStatus(String dataStatus) { this.dataStatus = dataStatus; }
    public Instant getAsOf() { return asOf; }
    public void setAsOf(Instant asOf) { this.asOf = asOf; }

    public BigDecimal getBtcRel1h() { return btcRel1h; }
    public void setBtcRel1h(BigDecimal btcRel1h) { this.btcRel1h = btcRel1h; }
    public BigDecimal getBtcRel1d() { return btcRel1d; }
    public void setBtcRel1d(BigDecimal btcRel1d) { this.btcRel1d = btcRel1d; }
    public BigDecimal getBtcRel7d() { return btcRel7d; }
    public void setBtcRel7d(BigDecimal btcRel7d) { this.btcRel7d = btcRel7d; }
    public BigDecimal getBtcRel30d() { return btcRel30d; }
    public void setBtcRel30d(BigDecimal btcRel30d) { this.btcRel30d = btcRel30d; }
    public BigDecimal getBtcRel120d() { return btcRel120d; }
    public void setBtcRel120d(BigDecimal btcRel120d) { this.btcRel120d = btcRel120d; }
    public BigDecimal getPriceChange1hPct() { return priceChange1hPct; }
    public void setPriceChange1hPct(BigDecimal priceChange1hPct) { this.priceChange1hPct = priceChange1hPct; }
    public BigDecimal getPriceChange4hPct() { return priceChange4hPct; }
    public void setPriceChange4hPct(BigDecimal priceChange4hPct) { this.priceChange4hPct = priceChange4hPct; }
    public BigDecimal getPerf1d() { return perf1d; }
    public void setPerf1d(BigDecimal perf1d) { this.perf1d = perf1d; }
    public BigDecimal getPerf1w() { return perf1w; }
    public void setPerf1w(BigDecimal perf1w) { this.perf1w = perf1w; }
    public BigDecimal getPerf1m() { return perf1m; }
    public void setPerf1m(BigDecimal perf1m) { this.perf1m = perf1m; }
    public BigDecimal getPerf3m() { return perf3m; }
    public void setPerf3m(BigDecimal perf3m) { this.perf3m = perf3m; }
    public BigDecimal getPerf6m() { return perf6m; }
    public void setPerf6m(BigDecimal perf6m) { this.perf6m = perf6m; }
    public BigDecimal getPerf1y() { return perf1y; }
    public void setPerf1y(BigDecimal perf1y) { this.perf1y = perf1y; }

    public String getTrend1h() { return trend1h; }
    public void setTrend1h(String trend1h) { this.trend1h = trend1h; }
    public String getTrend1hPrev() { return trend1hPrev; }
    public void setTrend1hPrev(String trend1hPrev) { this.trend1hPrev = trend1hPrev; }
    public String getTrend1hTransition() { return trend1hTransition; }
    public void setTrend1hTransition(String trend1hTransition) { this.trend1hTransition = trend1hTransition; }
    public String getTrendShortTerm() { return trendShortTerm; }
    public void setTrendShortTerm(String trendShortTerm) { this.trendShortTerm = trendShortTerm; }
    public String getTrendMediumTerm() { return trendMediumTerm; }
    public void setTrendMediumTerm(String trendMediumTerm) { this.trendMediumTerm = trendMediumTerm; }
    public String getTrendLongTerm() { return trendLongTerm; }
    public void setTrendLongTerm(String trendLongTerm) { this.trendLongTerm = trendLongTerm; }
    public String getTrendShortPrev() { return trendShortPrev; }
    public void setTrendShortPrev(String trendShortPrev) { this.trendShortPrev = trendShortPrev; }
    public String getTrendMediumPrev() { return trendMediumPrev; }
    public void setTrendMediumPrev(String trendMediumPrev) { this.trendMediumPrev = trendMediumPrev; }
    public String getTrendLongPrev() { return trendLongPrev; }
    public void setTrendLongPrev(String trendLongPrev) { this.trendLongPrev = trendLongPrev; }
    public String getTrendShortTransition() { return trendShortTransition; }
    public void setTrendShortTransition(String trendShortTransition) { this.trendShortTransition = trendShortTransition; }
    public String getTrendMediumTransition() { return trendMediumTransition; }
    public void setTrendMediumTransition(String trendMediumTransition) { this.trendMediumTransition = trendMediumTransition; }
    public String getTrendLongTransition() { return trendLongTransition; }
    public void setTrendLongTransition(String trendLongTransition) { this.trendLongTransition = trendLongTransition; }

    public BigDecimal getRsi1h() { return rsi1h; }
    public void setRsi1h(BigDecimal rsi1h) { this.rsi1h = rsi1h; }
    public BigDecimal getRsiMa1h() { return rsiMa1h; }
    public void setRsiMa1h(BigDecimal rsiMa1h) { this.rsiMa1h = rsiMa1h; }
    public BigDecimal getRsi4h() { return rsi4h; }
    public void setRsi4h(BigDecimal rsi4h) { this.rsi4h = rsi4h; }
    public BigDecimal getRsiMa4h() { return rsiMa4h; }
    public void setRsiMa4h(BigDecimal rsiMa4h) { this.rsiMa4h = rsiMa4h; }
    public BigDecimal getRsi1d() { return rsi1d; }
    public void setRsi1d(BigDecimal rsi1d) { this.rsi1d = rsi1d; }
    public BigDecimal getRsiMa1d() { return rsiMa1d; }
    public void setRsiMa1d(BigDecimal rsiMa1d) { this.rsiMa1d = rsiMa1d; }
    public BigDecimal getRsi1w() { return rsi1w; }
    public void setRsi1w(BigDecimal rsi1w) { this.rsi1w = rsi1w; }
    public BigDecimal getRsiMa1w() { return rsiMa1w; }
    public void setRsiMa1w(BigDecimal rsiMa1w) { this.rsiMa1w = rsiMa1w; }
    public String getRsi1hZone() { return rsi1hZone; }
    public void setRsi1hZone(String rsi1hZone) { this.rsi1hZone = rsi1hZone; }
    public String getRsi4hZone() { return rsi4hZone; }
    public void setRsi4hZone(String rsi4hZone) { this.rsi4hZone = rsi4hZone; }
    public String getRsi1dZone() { return rsi1dZone; }
    public void setRsi1dZone(String rsi1dZone) { this.rsi1dZone = rsi1dZone; }
    public String getRsi1wZone() { return rsi1wZone; }
    public void setRsi1wZone(String rsi1wZone) { this.rsi1wZone = rsi1wZone; }
    public BigDecimal getStochFastValue() { return stochFastValue; }
    public void setStochFastValue(BigDecimal stochFastValue) { this.stochFastValue = stochFastValue; }
    public BigDecimal getStochSlowValue() { return stochSlowValue; }
    public void setStochSlowValue(BigDecimal stochSlowValue) { this.stochSlowValue = stochSlowValue; }
    public String getStochFastStatus() { return stochFastStatus; }
    public void setStochFastStatus(String stochFastStatus) { this.stochFastStatus = stochFastStatus; }
    public String getStochSlowStatus() { return stochSlowStatus; }
    public void setStochSlowStatus(String stochSlowStatus) { this.stochSlowStatus = stochSlowStatus; }

    public String getSupertrend1hDir() { return supertrend1hDir; }
    public void setSupertrend1hDir(String supertrend1hDir) { this.supertrend1hDir = supertrend1hDir; }
    public String getSupertrend4hDir() { return supertrend4hDir; }
    public void setSupertrend4hDir(String supertrend4hDir) { this.supertrend4hDir = supertrend4hDir; }
    public String getSupertrend1dDir() { return supertrend1dDir; }
    public void setSupertrend1dDir(String supertrend1dDir) { this.supertrend1dDir = supertrend1dDir; }
    public String getSupertrend1wDir() { return supertrend1wDir; }
    public void setSupertrend1wDir(String supertrend1wDir) { this.supertrend1wDir = supertrend1wDir; }
    public BigDecimal getSupertrend1hFlipPrice() { return supertrend1hFlipPrice; }
    public void setSupertrend1hFlipPrice(BigDecimal supertrend1hFlipPrice) { this.supertrend1hFlipPrice = supertrend1hFlipPrice; }
    public BigDecimal getSupertrend4hFlipPrice() { return supertrend4hFlipPrice; }
    public void setSupertrend4hFlipPrice(BigDecimal supertrend4hFlipPrice) { this.supertrend4hFlipPrice = supertrend4hFlipPrice; }
    public BigDecimal getSupertrend1dFlipPrice() { return supertrend1dFlipPrice; }
    public void setSupertrend1dFlipPrice(BigDecimal supertrend1dFlipPrice) { this.supertrend1dFlipPrice = supertrend1dFlipPrice; }
    public BigDecimal getSupertrend1wFlipPrice() { return supertrend1wFlipPrice; }
    public void setSupertrend1wFlipPrice(BigDecimal supertrend1wFlipPrice) { this.supertrend1wFlipPrice = supertrend1wFlipPrice; }
    public BigDecimal getDailySignedChangePct() { return dailySignedChangePct; }
    public void setDailySignedChangePct(BigDecimal dailySignedChangePct) { this.dailySignedChangePct = dailySignedChangePct; }
    public BigDecimal getDailyAbsChangePct() { return dailyAbsChangePct; }
    public void setDailyAbsChangePct(BigDecimal dailyAbsChangePct) { this.dailyAbsChangePct = dailyAbsChangePct; }
    public BigDecimal getAvg10dAbsChangePct() { return avg10dAbsChangePct; }
    public void setAvg10dAbsChangePct(BigDecimal avg10dAbsChangePct) { this.avg10dAbsChangePct = avg10dAbsChangePct; }
    public BigDecimal getAttentionVolumeRatio() { return attentionVolumeRatio; }
    public void setAttentionVolumeRatio(BigDecimal attentionVolumeRatio) { this.attentionVolumeRatio = attentionVolumeRatio; }
    public boolean isAttentionVolumeTriggered() { return attentionVolumeTriggered; }
    public void setAttentionVolumeTriggered(boolean attentionVolumeTriggered) { this.attentionVolumeTriggered = attentionVolumeTriggered; }
    public String getAttentionVolumeDirection() { return attentionVolumeDirection; }
    public void setAttentionVolumeDirection(String attentionVolumeDirection) { this.attentionVolumeDirection = attentionVolumeDirection; }
    public BigDecimal getMacdLine() { return macdLine; }
    public void setMacdLine(BigDecimal macdLine) { this.macdLine = macdLine; }
    public BigDecimal getMacdSignalLine() { return macdSignalLine; }
    public void setMacdSignalLine(BigDecimal macdSignalLine) { this.macdSignalLine = macdSignalLine; }
    public BigDecimal getMacdHistogram() { return macdHistogram; }
    public void setMacdHistogram(BigDecimal macdHistogram) { this.macdHistogram = macdHistogram; }
    public String getMacdStatus() { return macdStatus; }
    public void setMacdStatus(String macdStatus) { this.macdStatus = macdStatus; }
    public BigDecimal getBbUpperPrice() { return bbUpperPrice; }
    public void setBbUpperPrice(BigDecimal bbUpperPrice) { this.bbUpperPrice = bbUpperPrice; }
    public BigDecimal getBbMiddlePrice() { return bbMiddlePrice; }
    public void setBbMiddlePrice(BigDecimal bbMiddlePrice) { this.bbMiddlePrice = bbMiddlePrice; }
    public BigDecimal getBbLowerPrice() { return bbLowerPrice; }
    public void setBbLowerPrice(BigDecimal bbLowerPrice) { this.bbLowerPrice = bbLowerPrice; }
    public String getBbUpperPosition() { return bbUpperPosition; }
    public void setBbUpperPosition(String bbUpperPosition) { this.bbUpperPosition = bbUpperPosition; }
    public String getBbLowerPosition() { return bbLowerPosition; }
    public void setBbLowerPosition(String bbLowerPosition) { this.bbLowerPosition = bbLowerPosition; }

    public String getSma9Vs12() { return sma9Vs12; }
    public void setSma9Vs12(String sma9Vs12) { this.sma9Vs12 = sma9Vs12; }
    public String getSma9Vs26() { return sma9Vs26; }
    public void setSma9Vs26(String sma9Vs26) { this.sma9Vs26 = sma9Vs26; }
    public String getSma9Vs50() { return sma9Vs50; }
    public void setSma9Vs50(String sma9Vs50) { this.sma9Vs50 = sma9Vs50; }
    public String getSma9Vs100() { return sma9Vs100; }
    public void setSma9Vs100(String sma9Vs100) { this.sma9Vs100 = sma9Vs100; }
    public String getEma9Vs12() { return ema9Vs12; }
    public void setEma9Vs12(String ema9Vs12) { this.ema9Vs12 = ema9Vs12; }
    public String getEma9Vs26() { return ema9Vs26; }
    public void setEma9Vs26(String ema9Vs26) { this.ema9Vs26 = ema9Vs26; }
    public String getEma9Vs50() { return ema9Vs50; }
    public void setEma9Vs50(String ema9Vs50) { this.ema9Vs50 = ema9Vs50; }
    public String getEma9Vs100() { return ema9Vs100; }
    public void setEma9Vs100(String ema9Vs100) { this.ema9Vs100 = ema9Vs100; }
    public String getEma12Vs501h() { return ema12Vs501h; }
    public void setEma12Vs501h(String ema12Vs501h) { this.ema12Vs501h = ema12Vs501h; }
    public String getEma12Vs504h() { return ema12Vs504h; }
    public void setEma12Vs504h(String ema12Vs504h) { this.ema12Vs504h = ema12Vs504h; }
    public String getEma12Vs501d() { return ema12Vs501d; }
    public void setEma12Vs501d(String ema12Vs501d) { this.ema12Vs501d = ema12Vs501d; }
    public BigDecimal getPivotPoint() { return pivotPoint; }
    public void setPivotPoint(BigDecimal pivotPoint) { this.pivotPoint = pivotPoint; }
    public BigDecimal getSupport1() { return support1; }
    public void setSupport1(BigDecimal support1) { this.support1 = support1; }
    public BigDecimal getSupport2() { return support2; }
    public void setSupport2(BigDecimal support2) { this.support2 = support2; }
    public BigDecimal getSupport3() { return support3; }
    public void setSupport3(BigDecimal support3) { this.support3 = support3; }
    public BigDecimal getResistance1() { return resistance1; }
    public void setResistance1(BigDecimal resistance1) { this.resistance1 = resistance1; }
    public BigDecimal getResistance2() { return resistance2; }
    public void setResistance2(BigDecimal resistance2) { this.resistance2 = resistance2; }
    public BigDecimal getResistance3() { return resistance3; }
    public void setResistance3(BigDecimal resistance3) { this.resistance3 = resistance3; }
}
