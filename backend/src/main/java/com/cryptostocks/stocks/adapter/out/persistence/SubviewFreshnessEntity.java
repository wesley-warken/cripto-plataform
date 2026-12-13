package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "st_subview_freshness")
public class SubviewFreshnessEntity {

    @Id
    @Column(name = "subview_key", nullable = false, length = 32)
    private String subviewKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "cadence_tier", nullable = false, length = 24)
    private CadenceTier cadenceTier;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private FreshnessStatus status;

    @Column(name = "last_valid_as_of_utc")
    private Instant lastValidAsOfUtc;

    @Column(name = "last_attempt_at", nullable = false)
    private Instant lastAttemptAt;

    @Column(name = "active_provider", nullable = false, length = 48)
    private String activeProvider;

    @Column(name = "user_notice_pt_br", length = 300)
    private String userNoticePtBr;

    protected SubviewFreshnessEntity() {
    }

    public SubviewFreshnessEntity(
        String subviewKey,
        CadenceTier cadenceTier,
        FreshnessStatus status,
        Instant lastValidAsOfUtc,
        Instant lastAttemptAt,
        String activeProvider,
        String userNoticePtBr
    ) {
        this.subviewKey = subviewKey;
        this.cadenceTier = cadenceTier;
        this.status = status;
        this.lastValidAsOfUtc = lastValidAsOfUtc;
        this.lastAttemptAt = lastAttemptAt;
        this.activeProvider = activeProvider;
        this.userNoticePtBr = userNoticePtBr;
    }

    public String getSubviewKey() { return subviewKey; }
    public CadenceTier getCadenceTier() { return cadenceTier; }
    public FreshnessStatus getStatus() { return status; }
    public Instant getLastValidAsOfUtc() { return lastValidAsOfUtc; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public String getActiveProvider() { return activeProvider; }
    public String getUserNoticePtBr() { return userNoticePtBr; }

    public void updateState(
        FreshnessStatus status,
        Instant lastValidAsOfUtc,
        Instant lastAttemptAt,
        String activeProvider,
        String userNoticePtBr
    ) {
        this.status = status;
        if (lastValidAsOfUtc != null) {
            this.lastValidAsOfUtc = lastValidAsOfUtc;
        }
        this.lastAttemptAt = lastAttemptAt;
        this.activeProvider = activeProvider;
        this.userNoticePtBr = userNoticePtBr;
    }
}
