package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.shared.domain.CurrencyCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pl_global_preference")
public class GlobalPreferenceJpaEntity {

    @Id
    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_currency", nullable = false, length = 3)
    private CurrencyCode preferredCurrency;

    @Column(name = "last_active_module", nullable = false, length = 40)
    private String lastActiveModule;

    @Column(name = "display_timezone", nullable = false, length = 64)
    private String displayTimezone;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected GlobalPreferenceJpaEntity() {
    }

    public GlobalPreferenceJpaEntity(
        UUID ownerId,
        CurrencyCode preferredCurrency,
        String lastActiveModule,
        String displayTimezone,
        Instant createdAt,
        Instant updatedAt
    ) {
        this.ownerId = ownerId;
        this.preferredCurrency = preferredCurrency;
        this.lastActiveModule = lastActiveModule;
        this.displayTimezone = displayTimezone;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getOwnerId() { return ownerId; }
    public CurrencyCode getPreferredCurrency() { return preferredCurrency; }
    public String getLastActiveModule() { return lastActiveModule; }
    public String getDisplayTimezone() { return displayTimezone; }
    public int getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void applyUpdate(
        CurrencyCode preferredCurrency,
        String lastActiveModule,
        String displayTimezone,
        Instant updatedAt
    ) {
        this.preferredCurrency = preferredCurrency;
        this.lastActiveModule = lastActiveModule;
        this.displayTimezone = displayTimezone;
        this.updatedAt = updatedAt;
    }
}
