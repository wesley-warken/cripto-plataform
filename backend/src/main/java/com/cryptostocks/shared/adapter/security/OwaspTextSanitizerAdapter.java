package com.cryptostocks.shared.adapter.security;

import com.cryptostocks.shared.port.TextSanitizerPort;
import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.stereotype.Component;

/**
 * OWASP Java HTML Sanitizer (20261110.1) implementation of TextSanitizerPort.
 * Strips 100% HTML/scripts, normalizes Unicode NFC, blocks Log Injection and dangerous URLs,
 * and enforces strictly non-advisory tone (Constitution Principle VI / Gate G8).
 */
@Component
public class OwaspTextSanitizerAdapter implements TextSanitizerPort {

    private static final PolicyFactory STRICT_PLAIN_TEXT_POLICY = new HtmlPolicyBuilder().toFactory();
    private static final Pattern ANSI_ESCAPE_PATTERN = Pattern.compile("\\u001B\\[[;\\d]*[ -/]*[@-~]");
    private static final Pattern CONTROL_CHARS_PATTERN = Pattern.compile("[\\p{Cntrl}&&[^\\t\\n\\r]]");
    private static final Pattern WHITESPACE_COLLAPSE = Pattern.compile("\\s+");
    private static final Pattern LOG_UNSAFE_PATTERN = Pattern.compile("[\\r\\n\\p{Cntrl}]");

    private static final List<Pattern> PRESCRIPTIVE_PATTERNS = List.of(
        Pattern.compile("(?i)\\b(compre\\s+agora|compra\\s+forte|recomendamos\\s+comprar|recomendo\\s+comprar|hora\\s+de\\s+comprar|entre\\s+comprado|sinal\\s+de\\s+compra)\\b"),
        Pattern.compile("(?i)\\b(venda\\s+agora|venda\\s+imediatamente|venda\\s+forte|recomendamos\\s+vender|recomendo\\s+vender|hora\\s+de\\s+vender|entre\\s+vendido|sinal\\s+de\\s+venda)\\b"),
        Pattern.compile("(?i)\\b(alvo\\s+garantido|lucro\\s+garantido|retorno\\s+garantido|sem\\s+risco|garantia\\s+de\\s+alta)\\b"),
        Pattern.compile("(?i)\\b(strong\\s+buy|buy\\s+now|strong\\s+sell|sell\\s+now|guaranteed\\s+profit|guaranteed\\s+target)\\b")
    );

    private final OutboundUrlValidator urlValidator;

    public OwaspTextSanitizerAdapter(OutboundUrlValidator urlValidator) {
        this.urlValidator = urlValidator;
    }

    @Override
    public String toStrictPlainText(String rawInput, int maxLength) {
        if (rawInput == null) {
            return "";
        }
        String normalized = Normalizer.normalize(rawInput, Normalizer.Form.NFC);
        String stripped = STRICT_PLAIN_TEXT_POLICY.sanitize(normalized);
        // Decode harmless entities produced by OWASP serializer while stripping any angle brackets
        String plain = decodeSafeEntities(stripped)
            .replace("<", "")
            .replace(">", "");
        plain = CONTROL_CHARS_PATTERN.matcher(plain).replaceAll("");
        plain = WHITESPACE_COLLAPSE.matcher(plain).replaceAll(" ").trim();

        if (maxLength > 0 && plain.length() > maxLength) {
            return plain.substring(0, maxLength).trim();
        }
        return plain;
    }

    @Override
    public String sanitizeForLog(String rawValue) {
        if (rawValue == null) {
            return "";
        }
        String withoutAnsi = ANSI_ESCAPE_PATTERN.matcher(rawValue).replaceAll("");
        String sanitized = LOG_UNSAFE_PATTERN.matcher(withoutAnsi).replaceAll(" ").trim();
        return sanitized.length() > 512 ? sanitized.substring(0, 512) + "..." : sanitized;
    }

    @Override
    public String sanitizeExternalHttpsUrl(String rawUrl) {
        String trimmed = rawUrl == null ? "" : rawUrl.trim();
        urlValidator.validateExternalLink(trimmed);
        return trimmed;
    }

    @Override
    public String enforceNonAdvisoryTone(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String cleaned = toStrictPlainText(text, 4000);
        for (Pattern pattern : PRESCRIPTIVE_PATTERNS) {
            cleaned = pattern.matcher(cleaned).replaceAll("movimento observado em contexto informativo");
        }
        return cleaned;
    }

    private String decodeSafeEntities(String input) {
        return input
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#64;", "@")
            .replace("&#43;", "+")
            .replace("&#61;", "=");
    }
}
