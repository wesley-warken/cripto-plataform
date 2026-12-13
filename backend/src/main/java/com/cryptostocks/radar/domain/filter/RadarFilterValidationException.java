package com.cryptostocks.radar.domain.filter;

import java.util.Objects;

public final class RadarFilterValidationException extends RuntimeException {

    private final String field;
    private final String rejectedValue;

    public RadarFilterValidationException(String field, String message, String rejectedValue) {
        super(Objects.requireNonNull(message, "message must not be null"));
        this.field = field != null ? field : "conditions";
        this.rejectedValue = rejectedValue;
    }

    public String field() {
        return field;
    }

    public String rejectedValue() {
        return rejectedValue;
    }
}
