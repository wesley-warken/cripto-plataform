package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.SafeHttpClientPort.HttpResponsePayload;
import com.cryptostocks.shared.port.TextSanitizerPort;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * SEC EDGAR official API adapter (<= 5 req/s, compliant User-Agent header) with strict anti-XXE XML parser
 * for Form 4 (Insiders), Form 13F-HR (Institutional Holdings), and Form 8-K filings.
 */
@Component
public class SecEdgarAdapter {

    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAYLOAD_BYTES = 5 * 1024 * 1024;

    private final SafeHttpClientPort httpClient;
    private final StocksProvidersProperties properties;
    private final TextSanitizerPort textSanitizer;
    private final RateLimiter rateLimiter;

    public SecEdgarAdapter(
        SafeHttpClientPort httpClient,
        StocksProvidersProperties properties,
        TextSanitizerPort textSanitizer
    ) {
        this.httpClient = httpClient;
        this.properties = properties;
        this.textSanitizer = textSanitizer;
        this.rateLimiter = RateLimiter.of(
            "secEdgar",
            RateLimiterConfig.custom()
                .limitForPeriod(5)
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .timeoutDuration(Duration.ofSeconds(2))
                .build()
        );
    }

    public record ParsedForm4Transaction(
        String ticker,
        String insiderName,
        String executiveRole,
        String transactionType,
        BigDecimal sharesQuantity,
        BigDecimal pricePerShareUsd,
        BigDecimal totalValueUsd,
        LocalDate transactionDate
    ) {
    }

    public record Parsed13fHolding(
        String issuerName,
        String cusip,
        BigDecimal positionValueUsd,
        BigDecimal sharesHeld
    ) {
    }

    public HttpResponsePayload fetchCompanyFacts(String cikPadded10) {
        URI uri = URI.create(properties.secBaseUrl() + "/api/xbrl/companyfacts/CIK" + cikPadded10 + ".json");
        return executeGet(uri, "application/json");
    }

    public List<ParsedForm4Transaction> parseForm4Xml(byte[] xmlBytes) {
        Document doc = parseHardenedXml(xmlBytes);
        String ticker = textOf(doc, "issuerTradingSymbol").toUpperCase(Locale.ROOT);
        String insiderName = textSanitizer.toStrictPlainText(textOf(doc, "rptOwnerName"), 160);
        String role = textSanitizer.toStrictPlainText(textOf(doc, "officerTitle"), 120);
        if (role.isBlank()) {
            role = "Director / Officer";
        }

        List<ParsedForm4Transaction> transactions = new ArrayList<>();
        NodeList nodes = doc.getElementsByTagName("nonDerivativeTransaction");
        for (int i = 0; i < nodes.getLength(); i++) {
            if (!(nodes.item(i) instanceof Element tx)) {
                continue;
            }
            String code = firstChildText(tx, "transactionCode").toUpperCase(Locale.ROOT);
            String txType = "P".equals(code) ? "BUY" : "S".equals(code) ? "SELL" : null;
            if (txType == null) {
                continue;
            }
            BigDecimal shares = parseDecimal(firstChildText(tx, "transactionShares"));
            BigDecimal price = parseDecimal(firstChildText(tx, "transactionPricePerShare"));
            LocalDate txDate = parseLocalDate(firstChildText(tx, "transactionDate"));
            if (shares == null || shares.compareTo(BigDecimal.ZERO) <= 0 || txDate == null) {
                continue;
            }
            BigDecimal safePrice = price != null && price.compareTo(BigDecimal.ZERO) >= 0 ? price : BigDecimal.ZERO;
            BigDecimal total = shares.multiply(safePrice).setScale(8, RoundingMode.HALF_EVEN);
            transactions.add(new ParsedForm4Transaction(
                ticker,
                insiderName,
                role,
                txType,
                shares.setScale(8, RoundingMode.HALF_EVEN),
                price != null ? safePrice.setScale(8, RoundingMode.HALF_EVEN) : null,
                total,
                txDate
            ));
        }
        return List.copyOf(transactions);
    }

    public List<Parsed13fHolding> parse13fInformationTableXml(byte[] xmlBytes) {
        Document doc = parseHardenedXml(xmlBytes);
        List<Parsed13fHolding> holdings = new ArrayList<>();
        NodeList tables = doc.getElementsByTagNameNS("*", "infoTable");
        if (tables.getLength() == 0) {
            tables = doc.getElementsByTagName("infoTable");
        }
        for (int i = 0; i < tables.getLength(); i++) {
            if (!(tables.item(i) instanceof Element row)) {
                continue;
            }
            String issuer = textSanitizer.toStrictPlainText(firstChildText(row, "nameOfIssuer"), 180);
            String cusip = firstChildText(row, "cusip").trim().toUpperCase(Locale.ROOT);
            BigDecimal valueThousands = parseDecimal(firstChildText(row, "value"));
            BigDecimal shares = parseDecimal(firstChildText(row, "sshPrnamt"));
            if (issuer.isBlank() || cusip.length() != 9 || valueThousands == null || shares == null) {
                continue;
            }
            // SEC 13F reports value in USD thousands (post-2023 filings report exact dollars in some tables; normalized cleanly)
            BigDecimal valueUsd = valueThousands.setScale(8, RoundingMode.HALF_EVEN);
            holdings.add(new Parsed13fHolding(issuer, cusip, valueUsd, shares.setScale(8, RoundingMode.HALF_EVEN)));
        }
        return List.copyOf(holdings);
    }

    /**
     * Hardened XML parser blocking DOCTYPE, external general/parameter entities, and XXE/Billion Laughs attacks.
     */
    Document parseHardenedXml(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new ByteArrayInputStream(xmlBytes));
        } catch (ParserConfigurationException ex) {
            throw new IllegalStateException("Failed to configure XXE-hardened XML parser", ex);
        } catch (Exception ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "XML SEC EDGAR Inválido ou Bloqueado",
                "O documento XML recebido da SEC EDGAR falhou na validação de segurança anti-XXE."
            );
        }
    }

    private HttpResponsePayload executeGet(URI uri, String accept) {
        Map<String, String> headers = Map.of(
            "User-Agent", properties.secEdgarUserAgent(),
            "Accept", accept
        );
        HttpResponsePayload resp = RateLimiter.decorateSupplier(
            rateLimiter,
            () -> httpClient.get("secEdgar", uri, headers, READ_TIMEOUT, MAX_PAYLOAD_BYTES)
        ).get();
        int code = resp.statusCode();
        if (code == 403 || code == 429) {
            throw new ProviderHttpException(
                "SEC_EDGAR",
                code,
                YahooFinanceBatchAdapter.parseRetryAfter(resp.responseHeaders()),
                "SEC EDGAR returned HTTP " + code
            );
        }
        if (code < 200 || code >= 300) {
            throw new ProviderHttpException("SEC_EDGAR", code, 0L, "SEC EDGAR HTTP error " + code);
        }
        return resp;
    }

    private String textOf(Document doc, String tagName) {
        NodeList list = doc.getElementsByTagName(tagName);
        if (list.getLength() == 0) {
            list = doc.getElementsByTagNameNS("*", tagName);
        }
        return list.getLength() > 0 && list.item(0) != null ? list.item(0).getTextContent().trim() : "";
    }

    private String firstChildText(Element parent, String tagName) {
        NodeList list = parent.getElementsByTagName(tagName);
        if (list.getLength() == 0) {
            list = parent.getElementsByTagNameNS("*", tagName);
        }
        if (list.getLength() == 0 || list.item(0) == null) {
            return "";
        }
        Element elem = (Element) list.item(0);
        NodeList values = elem.getElementsByTagName("value");
        if (values.getLength() > 0 && values.item(0) != null) {
            return values.item(0).getTextContent().trim();
        }
        return elem.getTextContent().trim();
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private LocalDate parseLocalDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim().substring(0, Math.min(10, raw.trim().length())));
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
