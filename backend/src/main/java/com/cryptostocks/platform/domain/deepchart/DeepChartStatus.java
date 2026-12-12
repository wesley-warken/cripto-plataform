package com.cryptostocks.platform.domain.deepchart;

/**
 * Full 9-state persistence lifecycle for pl_deep_chart_analysis (data-model.md / V073)
 * with deterministic mapping to the 5 REST API DeepChartAnalysisStatus values (openapi.yaml).
 */
public enum DeepChartStatus {
    UPLOADED,
    VALIDATING,
    PROCESSING,
    COMPLETED,
    COMPLETED_PARTIAL_NO_SCALE,
    REJECTED_NOT_CHART,
    REJECTED_UNREADABLE,
    FAILED_AI_QUOTA,
    FAILED_PROVIDER;

    public boolean isRetryable() {
        return this == FAILED_AI_QUOTA || this == FAILED_PROVIDER;
    }

    public boolean isRejected() {
        return this == REJECTED_NOT_CHART || this == REJECTED_UNREADABLE;
    }

    public boolean isTerminalSuccess() {
        return this == COMPLETED || this == COMPLETED_PARTIAL_NO_SCALE;
    }

    /**
     * Maps the 9 database states cleanly to the 5 public REST API states defined in openapi.yaml.
     */
    public ApiStatus toApiStatus() {
        return switch (this) {
            case UPLOADED, VALIDATING, PROCESSING -> ApiStatus.PROCESSING;
            case COMPLETED -> ApiStatus.COMPLETED;
            case COMPLETED_PARTIAL_NO_SCALE -> ApiStatus.COMPLETED_PARTIAL_NO_SCALE;
            case FAILED_AI_QUOTA -> ApiStatus.FAILED_AI_QUOTA;
            case FAILED_PROVIDER, REJECTED_NOT_CHART, REJECTED_UNREADABLE -> ApiStatus.FAILED_PROVIDER;
        };
    }

    public enum ApiStatus {
        PROCESSING,
        COMPLETED,
        COMPLETED_PARTIAL_NO_SCALE,
        FAILED_AI_QUOTA,
        FAILED_PROVIDER
    }
}
