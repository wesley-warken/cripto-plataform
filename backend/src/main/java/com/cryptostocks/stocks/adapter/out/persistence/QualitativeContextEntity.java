package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "st_qualitative_context")
public class QualitativeContextEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "data_fingerprint", nullable = false, length = 64, columnDefinition = "char(64)")
    private String dataFingerprint;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "favor_points", nullable = false, columnDefinition = "jsonb")
    private List<String> favorPoints = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attention_points", nullable = false, columnDefinition = "jsonb")
    private List<String> attentionPoints = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_points", nullable = false, columnDefinition = "jsonb")
    private List<String> riskPoints = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "generation_source", nullable = false, length = 24)
    private GenerationSource generationSource;

    @Column(name = "non_advisory_disclaimer", nullable = false, columnDefinition = "text")
    private String nonAdvisoryDisclaimer;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected QualitativeContextEntity() {
    }

    public QualitativeContextEntity(
        UUID id,
        String ticker,
        LocalDate snapshotDate,
        String dataFingerprint,
        List<String> favorPoints,
        List<String> attentionPoints,
        List<String> riskPoints,
        GenerationSource generationSource,
        String nonAdvisoryDisclaimer,
        Instant generatedAt,
        Instant expiresAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.ticker = ticker;
        this.snapshotDate = snapshotDate;
        this.dataFingerprint = dataFingerprint;
        this.favorPoints = new ArrayList<>(favorPoints);
        this.attentionPoints = new ArrayList<>(attentionPoints);
        this.riskPoints = new ArrayList<>(riskPoints);
        this.generationSource = generationSource;
        this.nonAdvisoryDisclaimer = nonAdvisoryDisclaimer;
        this.generatedAt = generatedAt;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public String getTicker() { return ticker; }
    public LocalDate getSnapshotDate() { return snapshotDate; }
    public String getDataFingerprint() { return dataFingerprint; }
    public List<String> getFavorPoints() { return favorPoints; }
    public List<String> getAttentionPoints() { return attentionPoints; }
    public List<String> getRiskPoints() { return riskPoints; }
    public GenerationSource getGenerationSource() { return generationSource; }
    public String getNonAdvisoryDisclaimer() { return nonAdvisoryDisclaimer; }
    public Instant getGeneratedAt() { return generatedAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
