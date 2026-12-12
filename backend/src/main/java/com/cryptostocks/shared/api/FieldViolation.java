package com.cryptostocks.shared.api;

import java.util.Objects;

public record FieldViolation(
    String field,
    String message,
    String rejectedValue
) {
    public FieldViolation {
        Objects.requireNonNull(field, "field must not be null");
        Objects.requireNonNull(message, "message must not be null");
    }

    public static FieldViolation of(String field, String message) {
        return new FieldViolation(field, message, null);
    }
}
