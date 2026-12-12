package com.cryptostocks.shared.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure domain/application exception mapped cleanly to RFC 9457 ProblemDetail in the web layer.
 */
public class PlatformException extends RuntimeException {

    private final ErrorCode errorCode;
    private final int httpStatus;
    private final String title;
    private final Map<String, Object> extensions;

    public PlatformException(ErrorCode errorCode, int httpStatus, String title, String detail) {
        this(errorCode, httpStatus, title, detail, Map.of());
    }

    public PlatformException(
        ErrorCode errorCode,
        int httpStatus,
        String title,
        String detail,
        Map<String, Object> extensions
    ) {
        super(Objects.requireNonNull(detail, "detail must not be null"));
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.httpStatus = httpStatus;
        this.title = Objects.requireNonNull(title, "title must not be null");
        this.extensions = extensions == null || extensions.isEmpty()
            ? Map.of()
            : Collections.unmodifiableMap(new LinkedHashMap<>(extensions));
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String title() {
        return title;
    }

    public Map<String, Object> extensions() {
        return extensions;
    }

    public enum ErrorCode {
        VALIDATION_ERROR("validation-error"),
        RESOURCE_NOT_FOUND("resource-not-found"),
        BUSINESS_RULE_VIOLATION("business-rule-violation"),
        RATE_LIMIT_EXCEEDED("rate-limit-exceeded"),
        PAYLOAD_TOO_LARGE("payload-too-large"),
        UNSUPPORTED_MEDIA_TYPE("unsupported-media-type"),
        INVALID_IMAGE_CONTENT("invalid-image-content"),
        AI_QUOTA_EXCEEDED("ai-quota-exceeded"),
        UPSTREAM_UNAVAILABLE("upstream-unavailable");

        private final String slug;

        ErrorCode(String slug) {
            this.slug = slug;
        }

        public String typeUri() {
            return "https://cryptostocks.local/errors/" + slug;
        }
    }
}
