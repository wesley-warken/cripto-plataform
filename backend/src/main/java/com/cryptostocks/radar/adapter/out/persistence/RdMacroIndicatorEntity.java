package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "rd_macro_indicator")
public class RdMacroIndicatorEntity {

    @Id
    @Column(name = "indicator_key", length = 32, nullable = false)
    private String indicatorKey;

    @Column(name = "display_label", length = 64, nullable = false)
    private String displayLabel;

    @Column(name = "numeric_value", precision = 20, scale = 8)
    private BigDecimal numericValue;

    @Column(name = "unit", length = 16, nullable = false)
    private String unit;

    @Column(name = "classification", length = 32)
    private String classification;

    @Column(name = "change_pct_24h", precision = 12, scale = 4)
    private BigDecimal changePct24h;

    @Column(name = "status", length = 16, nullable = false)
    private String status;

    @Column(name = "source_provider", length = 32)
    private String sourceProvider;

    @Column(name = "source_as_of")
    private Instant sourceAsOf;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "last_error_code", length = 48)
    private String lastErrorCode;

    public RdMacroIndicatorEntity() {}

    public String getIndicatorKey() { return indicatorKey; }
    public void setIndicatorKey(String indicatorKey) { this.indicatorKey = indicatorKey; }
    public String getDisplayLabel() { return displayLabel; }
    public void setDisplayLabel(String displayLabel) { this.displayLabel = displayLabel; }
    public BigDecimal getNumericValue() { return numericValue; }
    public void setNumericValue(BigDecimal numericValue) { this.numericValue = numericValue; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getClassification() { return classification; }
    public void setClassification(String classification) { this.classification = classification; }
    public BigDecimal getChangePct24h() { return changePct24h; }
    public void setChangePct24h(BigDecimal changePct24h) { this.changePct24h = changePct24h; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSourceProvider() { return sourceProvider; }
    public void setSourceProvider(String sourceProvider) { this.sourceProvider = sourceProvider; }
    public Instant getSourceAsOf() { return sourceAsOf; }
    public void setSourceAsOf(Instant sourceAsOf) { this.sourceAsOf = sourceAsOf; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public void setLastAttemptAt(Instant lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }
    public String getLastErrorCode() { return lastErrorCode; }
    public void setLastErrorCode(String lastErrorCode) { this.lastErrorCode = lastErrorCode; }
}
