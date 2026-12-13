package com.cryptostocks.radar.api;

import java.time.Duration;
import java.util.Locale;

public enum RadarTimeframe {
    M30("30m", Duration.ofMinutes(30)),
    H1("1h", Duration.ofHours(1)),
    H4("4h", Duration.ofHours(4)),
    D1("1d", Duration.ofDays(1)),
    W1("1w", Duration.ofDays(7));

    private final String code;
    private final Duration duration;

    RadarTimeframe(String code, Duration duration) {
        this.code = code;
        this.duration = duration;
    }

    public String code() {
        return code;
    }

    public Duration duration() {
        return duration;
    }

    public static RadarTimeframe fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Timeframe must not be blank");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (RadarTimeframe tf : values()) {
            if (tf.code.equals(normalized) || tf.name().equalsIgnoreCase(normalized)) {
                return tf;
            }
        }
        throw new IllegalArgumentException("Unsupported RadarTimeframe: " + raw);
    }
}
