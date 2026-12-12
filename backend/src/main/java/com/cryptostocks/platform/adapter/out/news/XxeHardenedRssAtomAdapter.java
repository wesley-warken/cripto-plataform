package com.cryptostocks.platform.adapter.out.news;

import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * XXE-hardened direct RSS 2.0 / Atom 1.0 collector for crypto & macro publishers.
 * Uses conditional GET headers (ETag / If-Modified-Since) over SafeHttpClientPort and strictly
 * disables DOCTYPE declarations, external entities, XInclude, and external DTDs to neutralize
 * XXE and Billion Laughs XML bomb attacks.
 * ZERO SEC EDGAR 8-K or company-specific US filings (strictly owned by 004 stocks).
 */
@Component
public class XxeHardenedRssAtomAdapter implements NewsFeedProviderPort {

    private static final Logger log = LoggerFactory.getLogger(XxeHardenedRssAtomAdapter.class);

    public static final String PROVIDER_KEY = "RSS_AGGREGATOR";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_FEED_PAYLOAD_BYTES = 2 * 1024 * 1024;
    private static final int MAX_ITEMS_PER_FEED = 30;

    static final List<FeedSource> DEFAULT_FEEDS = List.of(
        new FeedSource(
            "CoinDesk",
            URI.create("https://www.coindesk.com/arc/outboundfeeds/rss/"),
            "en",
            List.of(NewsCategory.CRYPTO)
        ),
        new FeedSource(
            "Cointelegraph",
            URI.create("https://cointelegraph.com/rss"),
            "en",
            List.of(NewsCategory.CRYPTO)
        ),
        new FeedSource(
            "Decrypt",
            URI.create("https://decrypt.co/feed"),
            "en",
            List.of(NewsCategory.CRYPTO)
        ),
        new FeedSource(
            "CNBC",
            URI.create("https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114"),
            "en",
            List.of(NewsCategory.MACRO)
        ),
        new FeedSource(
            "InfoMoney",
            URI.create("https://www.infomoney.com.br/feed/"),
            "pt-BR",
            List.of(NewsCategory.MACRO, NewsCategory.B3)
        )
    );

    private final SafeHttpClientPort safeHttpClient;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;
    private final List<FeedSource> feeds;
    private final Map<URI, ConditionalValidators> conditionalCache = new ConcurrentHashMap<>();

    @Autowired
    public XxeHardenedRssAtomAdapter(
        SafeHttpClientPort safeHttpClient,
        TextSanitizerPort textSanitizer,
        Clock clock
    ) {
        this(safeHttpClient, textSanitizer, clock, DEFAULT_FEEDS);
    }

    XxeHardenedRssAtomAdapter(
        SafeHttpClientPort safeHttpClient,
        TextSanitizerPort textSanitizer,
        Clock clock,
        List<FeedSource> feeds
    ) {
        this.safeHttpClient = Objects.requireNonNull(safeHttpClient, "safeHttpClient must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.feeds = List.copyOf(Objects.requireNonNull(feeds, "feeds must not be null"));
    }

    @Override
    public String providerKey() {
        return PROVIDER_KEY;
    }

    @Override
    public ProviderFetchResult fetchLatestArticles() {
        List<RawNewsArticle> articles = new ArrayList<>();
        int availableFeeds = 0;
        int notModifiedFeeds = 0;

        for (FeedSource feed : feeds) {
            try {
                Map<String, String> headers = new LinkedHashMap<>();
                headers.put("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9");
                ConditionalValidators validators = conditionalCache.get(feed.uri());
                if (validators != null) {
                    if (validators.etag() != null && !validators.etag().isBlank()) {
                        headers.put("If-None-Match", validators.etag());
                    }
                    if (validators.lastModified() != null && !validators.lastModified().isBlank()) {
                        headers.put("If-Modified-Since", validators.lastModified());
                    }
                }

                SafeHttpClientPort.HttpResponsePayload payload = safeHttpClient.get(
                    PROVIDER_KEY,
                    feed.uri(),
                    headers,
                    READ_TIMEOUT,
                    MAX_FEED_PAYLOAD_BYTES
                );

                if (payload.statusCode() == 304) {
                    availableFeeds++;
                    notModifiedFeeds++;
                    continue;
                }
                if (payload.statusCode() != 200) {
                    log.warn("RSS feed {} returned HTTP {}", feed.sourceName(), payload.statusCode());
                    continue;
                }

                if ((payload.etag() != null && !payload.etag().isBlank())
                    || (payload.lastModified() != null && !payload.lastModified().isBlank())) {
                    conditionalCache.put(feed.uri(), new ConditionalValidators(payload.etag(), payload.lastModified()));
                }

                List<RawNewsArticle> parsed = parseFeedXml(
                    payload.body(),
                    feed.sourceName(),
                    feed.language(),
                    feed.defaultCategories()
                );
                articles.addAll(parsed);
                availableFeeds++;
            } catch (RuntimeException ex) {
                log.warn(
                    "RSS feed {} fetch/parse skipped: {}",
                    textSanitizer.sanitizeForLog(feed.sourceName()),
                    textSanitizer.sanitizeForLog(ex.getMessage())
                );
            }
        }

        if (availableFeeds == 0) {
            return ProviderFetchResult.unavailable(
                PROVIDER_KEY,
                "Nenhum feed RSS/Atom cripto/macro respondeu no ciclo atual."
            );
        }
        if (articles.isEmpty() && notModifiedFeeds == availableFeeds) {
            return ProviderFetchResult.notModified(PROVIDER_KEY);
        }
        return ProviderFetchResult.success(PROVIDER_KEY, articles);
    }

    /**
     * Parses RSS 2.0 or Atom 1.0 XML with strict XXE and XML bomb defenses enabled.
     */
    public List<RawNewsArticle> parseFeedXml(
        byte[] xmlBytes,
        String sourceName,
        String language,
        List<NewsCategory> defaultCategories
    ) {
        if (xmlBytes == null || xmlBytes.length == 0) {
            return List.of();
        }
        if (xmlBytes.length > MAX_FEED_PAYLOAD_BYTES) {
            throw new PlatformException(
                ErrorCode.PAYLOAD_TOO_LARGE,
                413,
                "Feed XML Acima do Limite",
                "O conteúdo XML do feed excede o limite máximo de segurança."
            );
        }

        Document document = parseSecureDocument(xmlBytes);
        Element root = document.getDocumentElement();
        if (root == null) {
            return List.of();
        }

        String rootName = localName(root).toLowerCase(Locale.ROOT);
        if ("feed".equals(rootName)) {
            return parseAtomEntries(document, sourceName, language, defaultCategories);
        }
        return parseRssItems(document, sourceName, language, defaultCategories);
    }

    private Document parseSecureDocument(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = createHardenedDocumentBuilderFactory();
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(SILENT_THROWING_ERROR_HANDLER);
            return builder.parse(new ByteArrayInputStream(xmlBytes));
        } catch (ParserConfigurationException ex) {
            throw new IllegalStateException("Hardened XML parser configuration failed", ex);
        } catch (SAXException | IOException ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Payload XML Rejeitado por Segurança",
                "O feed XML contém declarações DOCTYPE/entidades proibidas ou estrutura malformada."
            );
        }
    }

    static DocumentBuilderFactory createHardenedDocumentBuilderFactory() throws ParserConfigurationException {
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
        return factory;
    }

    private List<RawNewsArticle> parseRssItems(
        Document document,
        String sourceName,
        String language,
        List<NewsCategory> defaultCategories
    ) {
        NodeList itemNodes = document.getElementsByTagName("item");
        List<RawNewsArticle> articles = new ArrayList<>();
        int limit = Math.min(itemNodes.getLength(), MAX_ITEMS_PER_FEED);

        for (int i = 0; i < limit; i++) {
            if (!(itemNodes.item(i) instanceof Element item)) {
                continue;
            }
            String title = firstChildText(item, "title");
            String link = firstChildText(item, "link");
            if (title.isBlank() || link.isBlank()) {
                continue;
            }
            String description = firstChildText(item, "description");
            if (description.isBlank()) {
                description = firstChildText(item, "encoded");
            }
            String pubDate = firstChildText(item, "pubDate");
            if (pubDate.isBlank()) {
                pubDate = firstChildText(item, "date");
            }
            Instant publishedAt = parsePublishedAt(pubDate);

            articles.add(new RawNewsArticle(
                link,
                title,
                description,
                sourceName,
                language,
                publishedAt,
                defaultCategories,
                List.of()
            ));
        }
        return articles;
    }

    private List<RawNewsArticle> parseAtomEntries(
        Document document,
        String sourceName,
        String language,
        List<NewsCategory> defaultCategories
    ) {
        NodeList entryNodes = document.getElementsByTagNameNS("*", "entry");
        if (entryNodes.getLength() == 0) {
            entryNodes = document.getElementsByTagName("entry");
        }
        List<RawNewsArticle> articles = new ArrayList<>();
        int limit = Math.min(entryNodes.getLength(), MAX_ITEMS_PER_FEED);

        for (int i = 0; i < limit; i++) {
            if (!(entryNodes.item(i) instanceof Element entry)) {
                continue;
            }
            String title = firstChildText(entry, "title");
            String link = extractAtomLink(entry);
            if (title.isBlank() || link.isBlank()) {
                continue;
            }
            String summary = firstChildText(entry, "summary");
            if (summary.isBlank()) {
                summary = firstChildText(entry, "content");
            }
            String published = firstChildText(entry, "published");
            if (published.isBlank()) {
                published = firstChildText(entry, "updated");
            }
            Instant publishedAt = parsePublishedAt(published);

            articles.add(new RawNewsArticle(
                link,
                title,
                summary,
                sourceName,
                language,
                publishedAt,
                defaultCategories,
                List.of()
            ));
        }
        return articles;
    }

    private String extractAtomLink(Element entry) {
        NodeList children = entry.getChildNodes();
        String fallback = "";
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element el && "link".equalsIgnoreCase(localName(el))) {
                String href = el.getAttribute("href");
                if (href == null || href.isBlank()) {
                    href = el.getTextContent();
                }
                if (href != null && !href.isBlank()) {
                    String rel = el.getAttribute("rel");
                    if (rel == null || rel.isBlank() || "alternate".equalsIgnoreCase(rel)) {
                        return href.trim();
                    }
                    if (fallback.isBlank()) {
                        fallback = href.trim();
                    }
                }
            }
        }
        return fallback;
    }

    private String firstChildText(Element parent, String expectedLocalName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element el && expectedLocalName.equalsIgnoreCase(localName(el))) {
                String text = el.getTextContent();
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
            }
        }
        return "";
    }

    private String localName(Element element) {
        return element.getLocalName() != null ? element.getLocalName() : element.getTagName();
    }

    private Instant parsePublishedAt(String rawDate) {
        if (rawDate == null || rawDate.isBlank()) {
            return Instant.now(clock);
        }
        String trimmed = rawDate.trim();
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // try next parser
        }
        try {
            return OffsetDateTime.parse(trimmed, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant();
        } catch (DateTimeParseException ignored) {
            // try next parser
        }
        try {
            return ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeParseException ignored) {
            // try next parser
        }
        try {
            return ZonedDateTime.parse(trimmed).toInstant();
        } catch (DateTimeParseException ignored) {
            return Instant.now(clock);
        }
    }

    record FeedSource(
        String sourceName,
        URI uri,
        String language,
        List<NewsCategory> defaultCategories
    ) {}

    private record ConditionalValidators(String etag, String lastModified) {}

    private static final ErrorHandler SILENT_THROWING_ERROR_HANDLER = new ErrorHandler() {
        @Override
        public void warning(SAXParseException exception) {
            // ignore non-fatal XML warnings
        }

        @Override
        public void error(SAXParseException exception) throws SAXException {
            throw exception;
        }

        @Override
        public void fatalError(SAXParseException exception) throws SAXException {
            throw exception;
        }
    };
}
