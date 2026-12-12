package com.cryptostocks.shared.port;

public interface TextSanitizerPort {

    /** Remove 100% de HTML/scripts, caracteres de controle e normaliza Unicode NFC. */
    String toStrictPlainText(String rawInput, int maxLength);

    /** Remove CR/LF e sequências de controle para uso seguro em logs estruturados. */
    String sanitizeForLog(String rawValue);

    /** Valida e normaliza URL externa estritamente https:// (rejeita javascript:/data:/vbscript:). */
    String sanitizeExternalHttpsUrl(String rawUrl);

    /** Remove linguagem imperativa consultiva ou neutraliza saída que viole o Princípio VI (Gate G8). */
    String enforceNonAdvisoryTone(String text);
}
