package com.cryptostocks.stocks.domain.service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure domain guardrail ensuring zero prescriptive buy/sell advice in AI or fallback narratives (Gate G8).
 */
public final class NarrativeGuardrailValidator {

    private static final List<Pattern> FORBIDDEN_PATTERNS = List.of(
        Pattern.compile("\\b(compre|comprar agora|recomendamos comprar|sinal de compra)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
        Pattern.compile("\\b(venda agora|recomendamos vender|sinal de venda|desfaça-se)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
        Pattern.compile("\\b(hora de entrar|ponto de entrada garantido|alvo de preço garantido|retorno garantido)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE),
        Pattern.compile("\\b(strong buy|strong sell|buy now|sell now|guaranteed target)\\b", Pattern.CASE_INSENSITIVE)
    );

    public boolean isCompliant(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (Pattern pattern : FORBIDDEN_PATTERNS) {
            if (pattern.matcher(text).find()) {
                return false;
            }
        }
        return true;
    }

    public boolean areAllCompliant(List<String> points) {
        if (points == null || points.isEmpty()) {
            return false;
        }
        for (String point : points) {
            if (!isCompliant(point)) {
                return false;
            }
        }
        return true;
    }

    public boolean hasNonAdvisoryDisclaimer(String disclaimer) {
        if (disclaimer == null || disclaimer.isBlank()) {
            return false;
        }
        String lower = disclaimer.toLowerCase(Locale.ROOT);
        return lower.contains("informativ") && (lower.contains("recomendação") || lower.contains("recomendacao"));
    }
}
