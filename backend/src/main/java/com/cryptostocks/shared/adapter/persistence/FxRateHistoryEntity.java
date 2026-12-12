package com.cryptostocks.shared.adapter.persistence;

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
@Table(name = "sh_fx_rate_history")
public class FxRateHistoryEntity {

    @EmbeddedId
    private FxRateHistoryId id;

    @Column(name = "rate", nullable = false, precision = 20, scale = 8)
    private BigDecimal rate;

    protected FxRateHistoryEntity() {
    }

    public FxRateHistoryEntity(String pairCode, Instant recordedAt, BigDecimal rate) {
        this.id = new FxRateHistoryId(pairCode, recordedAt);
        this.rate = rate;
    }

    public FxRateHistoryId getId() { return id; }
    public BigDecimal getRate() { return rate; }

    @Embeddable
    public static class FxRateHistoryId implements Serializable {

        @Column(name = "pair_code", nullable = false, length = 10)
        private String pairCode;

        @Column(name = "recorded_at", nullable = false)
        private Instant recordedAt;

        protected FxRateHistoryId() {
        }

        public FxRateHistoryId(String pairCode, Instant recordedAt) {
            this.pairCode = pairCode;
            this.recordedAt = recordedAt;
        }

        public String getPairCode() { return pairCode; }
        public Instant getRecordedAt() { return recordedAt; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof FxRateHistoryId that)) return false;
            return Objects.equals(pairCode, that.pairCode) && Objects.equals(recordedAt, that.recordedAt);
        }

        @Override
        public int hashCode() {
            return Objects.hash(pairCode, recordedAt);
        }
    }
}
