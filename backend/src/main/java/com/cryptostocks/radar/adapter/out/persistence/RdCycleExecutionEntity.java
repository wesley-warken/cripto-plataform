package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rd_cycle_execution")
public class RdCycleExecutionEntity {

    @Id
    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "status", length = 24, nullable = false)
    private String status;

    @Column(name = "assets_processed", nullable = false)
    private int assetsProcessed;

    @Column(name = "assets_degraded", nullable = false)
    private int assetsDegraded;

    @Column(name = "binance_weight_used")
    private Integer binanceWeightUsed;

    @Column(name = "as_of", nullable = false)
    private Instant asOf;

    @Column(name = "error_summary", length = 500)
    private String errorSummary;

    public RdCycleExecutionEntity() {}

    public UUID getCycleId() { return cycleId; }
    public void setCycleId(UUID cycleId) { this.cycleId = cycleId; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getAssetsProcessed() { return assetsProcessed; }
    public void setAssetsProcessed(int assetsProcessed) { this.assetsProcessed = assetsProcessed; }
    public int getAssetsDegraded() { return assetsDegraded; }
    public void setAssetsDegraded(int assetsDegraded) { this.assetsDegraded = assetsDegraded; }
    public Integer getBinanceWeightUsed() { return binanceWeightUsed; }
    public void setBinanceWeightUsed(Integer binanceWeightUsed) { this.binanceWeightUsed = binanceWeightUsed; }
    public Instant getAsOf() { return asOf; }
    public void setAsOf(Instant asOf) { this.asOf = asOf; }
    public String getErrorSummary() { return errorSummary; }
    public void setErrorSummary(String errorSummary) { this.errorSummary = errorSummary; }
}
