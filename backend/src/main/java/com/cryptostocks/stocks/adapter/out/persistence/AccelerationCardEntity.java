package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.StageColor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "st_acceleration_card")
public class AccelerationCardEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "calculation_date", nullable = false)
    private LocalDate calculationDate;

    @Column(name = "score", nullable = false)
    private short score;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 24)
    private AccelerationStage stage;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_color", nullable = false, length = 16)
    private StageColor stageColor;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "component_scores_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Integer> componentScores = new LinkedHashMap<>();

    @Column(name = "explanation_pt_br", nullable = false, columnDefinition = "text")
    private String explanationPtBr;

    @Enumerated(EnumType.STRING)
    @Column(name = "generation_source", nullable = false, length = 24)
    private GenerationSource generationSource;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "key_metrics_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> keyMetrics = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "linked_news_ids", nullable = false, columnDefinition = "jsonb")
    private List<String> linkedNewsIds = new ArrayList<>();

    @Column(name = "non_advisory_disclaimer", nullable = false, columnDefinition = "text")
    private String nonAdvisoryDisclaimer;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    protected AccelerationCardEntity() {
    }

    public AccelerationCardEntity(
        UUID id,
        String ticker,
        LocalDate calculationDate,
        short score,
        AccelerationStage stage,
        StageColor stageColor,
        Map<String, Integer> componentScores,
        String explanationPtBr,
        GenerationSource generationSource,
        Map<String, String> keyMetrics,
        List<String> linkedNewsIds,
        String nonAdvisoryDisclaimer,
        Instant generatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.ticker = ticker;
        this.calculationDate = calculationDate;
        this.score = score;
        this.stage = stage;
        this.stageColor = stageColor;
        this.componentScores = new LinkedHashMap<>(componentScores);
        this.explanationPtBr = explanationPtBr;
        this.generationSource = generationSource;
        this.keyMetrics = new LinkedHashMap<>(keyMetrics);
        this.linkedNewsIds = linkedNewsIds == null ? new ArrayList<>() : new ArrayList<>(linkedNewsIds);
        this.nonAdvisoryDisclaimer = nonAdvisoryDisclaimer;
        this.generatedAt = generatedAt;
    }

    public UUID getId() { return id; }
    public String getTicker() { return ticker; }
    public LocalDate getCalculationDate() { return calculationDate; }
    public short getScore() { return score; }
    public AccelerationStage getStage() { return stage; }
    public StageColor getStageColor() { return stageColor; }
    public Map<String, Integer> getComponentScores() { return componentScores; }
    public String getExplanationPtBr() { return explanationPtBr; }
    public GenerationSource getGenerationSource() { return generationSource; }
    public Map<String, String> getKeyMetrics() { return keyMetrics; }
    public List<String> getLinkedNewsIds() { return linkedNewsIds; }
    public String getNonAdvisoryDisclaimer() { return nonAdvisoryDisclaimer; }
    public Instant getGeneratedAt() { return generatedAt; }
}
