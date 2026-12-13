package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.EconomicEventStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "st_economic_event")
public class EconomicEventEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "event_key", nullable = false, unique = true, length = 128)
    private String eventKey;

    @Column(name = "event_name", nullable = false, length = 200)
    private String eventName;

    @Column(name = "category", nullable = false, length = 48)
    private String category;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "scheduled_at_utc", nullable = false)
    private Instant scheduledAtUtc;

    @Column(name = "importance_level", nullable = false)
    private short importanceLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private EconomicEventStatus status;

    @Column(name = "actual_display", length = 48)
    private String actualDisplay;

    @Column(name = "actual_numeric", precision = 20, scale = 8)
    private BigDecimal actualNumeric;

    @Column(name = "forecast_display", length = 48)
    private String forecastDisplay;

    @Column(name = "previous_display", length = 48)
    private String previousDisplay;

    @Column(name = "unit_label", length = 24)
    private String unitLabel;

    @Column(name = "source_name", nullable = false, length = 24)
    private String sourceName;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EconomicEventEntity() {
    }

    public EconomicEventEntity(
        UUID id,
        String eventKey,
        String eventName,
        String category,
        LocalDate eventDate,
        Instant scheduledAtUtc,
        short importanceLevel,
        EconomicEventStatus status,
        String actualDisplay,
        BigDecimal actualNumeric,
        String forecastDisplay,
        String previousDisplay,
        String unitLabel,
        String sourceName,
        Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.eventKey = eventKey;
        this.eventName = eventName;
        this.category = category;
        this.eventDate = eventDate;
        this.scheduledAtUtc = scheduledAtUtc;
        this.importanceLevel = importanceLevel;
        this.status = status;
        this.actualDisplay = actualDisplay;
        this.actualNumeric = actualNumeric;
        this.forecastDisplay = forecastDisplay;
        this.previousDisplay = previousDisplay;
        this.unitLabel = unitLabel;
        this.sourceName = sourceName;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getEventKey() { return eventKey; }
    public String getEventName() { return eventName; }
    public String getCategory() { return category; }
    public LocalDate getEventDate() { return eventDate; }
    public Instant getScheduledAtUtc() { return scheduledAtUtc; }
    public short getImportanceLevel() { return importanceLevel; }
    public EconomicEventStatus getStatus() { return status; }
    public String getActualDisplay() { return actualDisplay; }
    public BigDecimal getActualNumeric() { return actualNumeric; }
    public String getForecastDisplay() { return forecastDisplay; }
    public String getPreviousDisplay() { return previousDisplay; }
    public String getUnitLabel() { return unitLabel; }
    public String getSourceName() { return sourceName; }
    public Instant getUpdatedAt() { return updatedAt; }
}
