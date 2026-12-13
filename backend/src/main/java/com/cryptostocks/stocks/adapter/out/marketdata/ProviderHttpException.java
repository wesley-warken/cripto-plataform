package com.cryptostocks.stocks.adapter.out.marketdata;

/**
 * Exception raised by Stocks external provider adapters when receiving HTTP 403/429 or upstream errors,
 * enabling deterministic Resilience4j CircuitBreaker transitions and automatic failover.
 */
public class ProviderHttpException extends RuntimeException {

    private final String providerKey;
    private final int statusCode;
    private final long retryAfterSeconds;

    public ProviderHttpException(String providerKey, int statusCode, long retryAfterSeconds, String message) {
        super(message);
        this.providerKey = providerKey;
        this.statusCode = statusCode;
        this.retryAfterSeconds = Math.max(0L, retryAfterSeconds);
    }

    public String providerKey() {
        return providerKey;
    }

    public int statusCode() {
        return statusCode;
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }

    public boolean isForbiddenOrRateLimited() {
        return statusCode == 403 || statusCode == 429;
    }
}
