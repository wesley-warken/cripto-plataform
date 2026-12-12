package com.cryptostocks.shared.adapter.security;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Logback ClassicConverter that redacts credentials/tokens/API keys, strips CR/LF and ANSI
 * escape sequences (anti-Log Injection), and JSON-escapes quotes/backslashes for ECS output.
 */
public class SecretRedactingConverter extends ClassicConverter {

    private static final Pattern ANSI_PATTERN = Pattern.compile("\\u001B\\[[;\\d]*[ -/]*[@-~]");
    private static final Pattern LINE_BREAK_PATTERN = Pattern.compile("[\\r\\n\\t]+");

    private static final List<Pattern> SECRET_PATTERNS = List.of(
        Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{8,}"),
        Pattern.compile("(?i)((?:api[_-]?key|token|secret|password|passwd|authorization|client[_-]?secret)\\s*[:=]\\s*['\"]?)([^\\s,'\"&;}{]+)"),
        Pattern.compile("\\b(AIza[0-9A-Za-z_-]{20,})\\b"),
        Pattern.compile("\\b(sk-[0-9A-Za-z_-]{16,})\\b")
    );

    @Override
    public String convert(ILoggingEvent event) {
        if (event == null || event.getFormattedMessage() == null) {
            return "";
        }
        return redactAndEscape(event.getFormattedMessage());
    }

    public static String redactAndEscape(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String sanitized = ANSI_PATTERN.matcher(raw).replaceAll("");
        sanitized = LINE_BREAK_PATTERN.matcher(sanitized).replaceAll(" ");

        for (Pattern pattern : SECRET_PATTERNS) {
            if (pattern.matcher("").groupCount() >= 2) {
                sanitized = pattern.matcher(sanitized).replaceAll("$1[REDACTED]");
            } else {
                sanitized = pattern.matcher(sanitized).replaceAll("[REDACTED]");
            }
        }

        // Escape JSON string control characters for safe ECS JSON emission
        return sanitized
            .replace("\\", "\\\\")
            .replace("\"", "\\\"");
    }
}
