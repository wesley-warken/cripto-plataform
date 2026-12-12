package com.cryptostocks.platform.domain.news;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure deterministic asset extraction and thematic categorization policy for market news.
 */
public final class NewsAssetMentionExtractor {

    private static final Pattern CASHTAG_PATTERN = Pattern.compile("\\$([A-Za-z][A-Za-z0-9._-]{1,11})\\b");
    private static final Pattern PAREN_TICKER_PATTERN = Pattern.compile("\\(([A-Z][A-Z0-9._-]{1,11})\\)");
    private static final Pattern UPPERCASE_TOKEN_PATTERN = Pattern.compile("\\b([A-Z]{2,6}[0-9]{0,2})\\b");
    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private static final Map<String, String> KNOWN_ASSET_ALIASES = buildKnownAliases();
    private static final Set<String> STOPWORD_TICKERS = Set.of(
        "THE", "AND", "FOR", "WITH", "FROM", "THAT", "THIS", "WILL", "HAVE", "BEEN", "ARE", "NOT",
        "BUT", "ALL", "NEW", "NOW", "OUT", "WHO", "WHY", "HOW", "CAN", "MAY", "ITS", "OUR", "YOU",
        "SEC", "FED", "ETF", "ETFS", "GDP", "CPI", "PPI", "USD", "BRL", "EUR", "GBP", "JPY", "CEO",
        "CFO", "CTO", "IPO", "USA", "ECB", "IMF", "BCB", "CVM", "COPOM", "SELIC", "OPEC", "NATO",
        "AI", "US", "UK", "EU", "CNBC", "WSJ", "NYT", "FT", "CNN", "BBC", "NEWS", "LIVE", "HIGH",
        "LOW", "TOP", "BIG", "NEXT", "LAST", "YEAR", "WEEK", "DAYS", "HOUR", "TIME", "RATE", "BANK",
        "FUND", "DEFI", "NFT", "DAO", "ATH", "ATL", "YTD", "QOQ", "YOY", "MOM", "EM", "DE", "DA",
        "DO", "NA", "NO", "OS", "AS", "UM", "POR", "COM", "QUE", "PARA", "MAIS", "COMO", "SEM",
        "SOB", "ATE", "DOS", "DAS", "NOS", "NAS", "HOJE", "ALTA", "QUEDA", "MERCADO"
    );

    private NewsAssetMentionExtractor() {
    }

    @FunctionalInterface
    public interface AssetLookup {
        Optional<AssetMatch> findByAliasOrSymbol(String rawToken);
    }

    public record AssetMatch(
        AssetSymbol symbol,
        MarketType marketType,
        String displayName
    ) {}

    public static List<CitedAsset> extractCitedAssets(
        String title,
        String summary,
        List<String> hintSymbols,
        AssetLookup assetLookup
    ) {
        if (assetLookup == null) {
            return List.of();
        }
        Set<String> candidateTokens = new LinkedHashSet<>();

        if (hintSymbols != null) {
            for (String hint : hintSymbols) {
                if (hint != null && !hint.isBlank()) {
                    String cleaned = hint.trim().toUpperCase(Locale.ROOT);
                    if (cleaned.length() <= 24 && !STOPWORD_TICKERS.contains(cleaned)) {
                        candidateTokens.add(cleaned);
                    }
                }
            }
        }

        String combined = ((title == null ? "" : title) + " " + (summary == null ? "" : summary)).trim();
        if (!combined.isEmpty()) {
            Matcher cashtags = CASHTAG_PATTERN.matcher(combined);
            while (cashtags.find()) {
                candidateTokens.add(cashtags.group(1).toUpperCase(Locale.ROOT));
            }

            Matcher parenTickers = PAREN_TICKER_PATTERN.matcher(combined);
            while (parenTickers.find()) {
                String token = parenTickers.group(1).toUpperCase(Locale.ROOT);
                if (!STOPWORD_TICKERS.contains(token)) {
                    candidateTokens.add(token);
                }
            }

            String normalizedLower = stripAccents(combined).toLowerCase(Locale.ROOT);
            for (Map.Entry<String, String> alias : KNOWN_ASSET_ALIASES.entrySet()) {
                if (containsWholePhrase(normalizedLower, alias.getKey())) {
                    candidateTokens.add(alias.getValue());
                }
            }

            Matcher uppercaseTokens = UPPERCASE_TOKEN_PATTERN.matcher(combined);
            while (uppercaseTokens.find()) {
                String token = uppercaseTokens.group(1);
                if (!STOPWORD_TICKERS.contains(token)) {
                    candidateTokens.add(token);
                }
            }
        }

        Map<String, CitedAsset> resolved = new LinkedHashMap<>();
        for (String token : candidateTokens) {
            assetLookup.findByAliasOrSymbol(token).ifPresent(match -> {
                String key = match.symbol().value() + "|" + match.marketType().name();
                resolved.putIfAbsent(key, CitedAsset.of(match.symbol(), match.marketType(), match.displayName()));
            });
        }
        return List.copyOf(resolved.values());
    }

    public static List<NewsCategory> classifyCategories(
        String title,
        String summary,
        List<NewsCategory> hintCategories,
        List<CitedAsset> citedAssets
    ) {
        Set<NewsCategory> categories = new LinkedHashSet<>();
        if (hintCategories != null) {
            for (NewsCategory hint : hintCategories) {
                if (hint != null) {
                    categories.add(hint);
                }
            }
        }

        if (citedAssets != null) {
            for (CitedAsset asset : citedAssets) {
                switch (asset.marketType()) {
                    case CRYPTO -> categories.add(NewsCategory.CRYPTO);
                    case US_STOCK, ETF, INDEX -> categories.add(NewsCategory.STOCKS);
                    case B3_STOCK -> categories.add(NewsCategory.B3);
                }
            }
        }

        String text = stripAccents(((title == null ? "" : title) + " " + (summary == null ? "" : summary)))
            .toLowerCase(Locale.ROOT);

        if (containsAny(text, "sec ", " cvm", "regulacao", "regulat", "compliance", "lawsuit", "mica", "legislation", "tributa", "imposto")) {
            categories.add(NewsCategory.REGULATION);
        }
        if (containsAny(text, "federal reserve", "fed ", "inflacao", "inflation", "juros", "interest rate", "cpi", "gdp", "pib", "selic", "copom", "dolar", "dollar", "treasury", "recession", "petroleo", "macro")) {
            categories.add(NewsCategory.MACRO);
        }
        if (containsAny(text, "ibovespa", "bovespa", " b3 ", "petrobras", "banco central do brasil", "copom", "selic")) {
            categories.add(NewsCategory.B3);
        }
        if (containsAny(text, "bitcoin", "ethereum", "crypto", "cripto", "blockchain", "defi", "altcoin", "stablecoin", "solana", "halving", "web3", "dogecoin", "toncoin", "popcat")) {
            categories.add(NewsCategory.CRYPTO);
        }
        if (containsAny(text, "nasdaq", "s&p 500", "wall street", "nyse", "earnings", "stocks", "acoes", "nvidia", "apple", "microsoft")) {
            categories.add(NewsCategory.STOCKS);
        }

        if (categories.isEmpty()) {
            categories.add(NewsCategory.MACRO);
        }
        return new ArrayList<>(categories);
    }

    private static boolean containsAny(String haystack, String... needles) {
        String padded = " " + haystack + " ";
        for (String needle : needles) {
            if (padded.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsWholePhrase(String haystack, String phrase) {
        int index = haystack.indexOf(phrase);
        while (index >= 0) {
            boolean startOk = index == 0 || !Character.isLetterOrDigit(haystack.charAt(index - 1));
            int end = index + phrase.length();
            boolean endOk = end >= haystack.length() || !Character.isLetterOrDigit(haystack.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            index = haystack.indexOf(phrase, index + 1);
        }
        return false;
    }

    private static String stripAccents(String input) {
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return DIACRITICS_PATTERN.matcher(decomposed).replaceAll("");
    }

    private static Map<String, String> buildKnownAliases() {
        Map<String, String> aliases = new LinkedHashMap<>();
        aliases.put("bitcoin", "BTC");
        aliases.put("ethereum", "ETH");
        aliases.put("ether", "ETH");
        aliases.put("tether", "USDT");
        aliases.put("solana", "SOL");
        aliases.put("usd coin", "USDC");
        aliases.put("dogecoin", "DOGE");
        aliases.put("toncoin", "TON");
        aliases.put("popcat", "POPCAT");
        aliases.put("nvidia", "NVDA");
        aliases.put("apple", "AAPL");
        aliases.put("microsoft", "MSFT");
        aliases.put("s&p 500", "SPY");
        aliases.put("spdr s&p 500", "SPY");
        aliases.put("petrobras", "PETR4");
        aliases.put("vale", "VALE3");
        aliases.put("itau unibanco", "ITUB4");
        aliases.put("itau", "ITUB4");
        return Map.copyOf(aliases);
    }
}
