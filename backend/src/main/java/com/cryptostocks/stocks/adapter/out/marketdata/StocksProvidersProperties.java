package com.cryptostocks.stocks.adapter.out.marketdata;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Immutable configuration binding for Stocks Intelligence external free-tier providers (app.stocks.*).
 * Zero secrets hardcoded; reads exclusively from application.yml / environment variables.
 */
@ConfigurationProperties(prefix = "app.stocks")
public record StocksProvidersProperties(
    SchedulerProperties scheduler,
    String secEdgarUserAgent,
    String finnhubApiKey,
    String fredApiKey,
    String yahooBaseUrl,
    String secBaseUrl,
    String finnhubBaseUrl,
    String nasdaqBaseUrl,
    String fredBaseUrl
) {
    public StocksProvidersProperties {
        scheduler = scheduler != null ? scheduler : new SchedulerProperties(false);
        secEdgarUserAgent = (secEdgarUserAgent == null || secEdgarUserAgent.isBlank())
            ? "BitKrynPlatform/1.0 (contact@bitkryn.local)"
            : secEdgarUserAgent;
        finnhubApiKey = finnhubApiKey == null ? "" : finnhubApiKey;
        fredApiKey = fredApiKey == null ? "" : fredApiKey;
        yahooBaseUrl = defaultIfBlank(yahooBaseUrl, "https://query1.finance.yahoo.com");
        secBaseUrl = defaultIfBlank(secBaseUrl, "https://data.sec.gov");
        finnhubBaseUrl = defaultIfBlank(finnhubBaseUrl, "https://finnhub.io/api/v1");
        nasdaqBaseUrl = defaultIfBlank(nasdaqBaseUrl, "https://api.nasdaq.com");
        fredBaseUrl = defaultIfBlank(fredBaseUrl, "https://api.stlouisfed.org/fred");
    }

    private static String defaultIfBlank(String candidate, String fallback) {
        return (candidate == null || candidate.isBlank()) ? fallback : candidate;
    }

    public record SchedulerProperties(boolean enabled) {
    }
}
