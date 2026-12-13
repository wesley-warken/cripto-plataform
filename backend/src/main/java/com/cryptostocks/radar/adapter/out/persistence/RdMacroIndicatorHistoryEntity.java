package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "rd_macro_indicator_history")
public class RdMacroIndicatorHistoryEntity {

    @EmbeddedId
    private MacroHistoryId id;

    @Column(name = "numeric_value", precision = 20, scale = 8, nullable = false)
    private BigDecimal numericValue;

    @Column(name = "classification", length = 32)
    private String classification;

    @Column(name = "source_provider", length = 32, nullable = false)
    private String sourceProvider;

    public RdMacroIndicatorHistoryEntity() {}

    public MacroHistoryId getId() { return id; }
    public void setId(MacroHistoryId id) { this.id = id; }
    public BigDecimal getNumericValue() { return numericValue; }
    public void setNumericValue(BigDecimal numericValue) { this.numericValue = numericValue; }
    public String getClassification() { return classification; }
    public void setClassification(String classification) { this.classification = classification; }
    public String getSourceProvider() { return sourceProvider; }
    public void setSourceProvider(String sourceProvider) { this.sourceProvider = sourceProvider; }

    @Embeddable
    public static class MacroHistoryId implements Serializable {
        @Column(name = "indicator_key", length = 32, nullable = false)
        private String indicatorKey;

        @Column(name = "observed_at", nullable = false)
        private Instant observedAt;

        public MacroHistoryId() {}

        public MacroHistoryId(String indicatorKey, Instant observedAt) {
            this.indicatorKey = indicatorKey;
            this.observedAt = observedAt;
        }

        public String getIndicatorKey() { return indicatorKey; }
        public void setIndicatorKey(String indicatorKey) { this.indicatorKey = indicatorKey; }
        public Instant getObservedAt() { return observedAt; }
        public void setObservedAt(Instant observedAt) { this.observedAt = observedAt; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof MacroHistoryId that)) return false;
            return Objects.equals(indicatorKey, that.indicatorKey)
                && Objects.equals(observedAt, that.observedAt);
        }

        @Override
        public int hashCode() {
            return Objects.hash(indicatorKey, observedAt);
        }
    }
}
