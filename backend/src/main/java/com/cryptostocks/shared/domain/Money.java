package com.cryptostocks.shared.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

public record Money(BigDecimal amount, CurrencyCode currency) {

    public static final MathContext FINANCIAL_CONTEXT = new MathContext(20, RoundingMode.HALF_EVEN);
    public static final int FINANCIAL_SCALE = 8;

    public Money {
        Objects.requireNonNull(amount, "Money amount must not be null");
        Objects.requireNonNull(currency, "Money currency must not be null");
    }

    public static Money zero(CurrencyCode currency) {
        return new Money(BigDecimal.ZERO.setScale(FINANCIAL_SCALE, RoundingMode.HALF_EVEN), currency);
    }

    public static Money of(BigDecimal amount, CurrencyCode currency) {
        return new Money(amount, currency);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount, FINANCIAL_CONTEXT), this.currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.subtract(other.amount, FINANCIAL_CONTEXT), this.currency);
    }

    public Money multiply(BigDecimal factor) {
        Objects.requireNonNull(factor, "Factor must not be null");
        return new Money(this.amount.multiply(factor, FINANCIAL_CONTEXT), this.currency);
    }

    public Money divide(BigDecimal divisor) {
        Objects.requireNonNull(divisor, "Divisor must not be null");
        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("Divisor must not be zero");
        }
        return new Money(this.amount.divide(divisor, FINANCIAL_CONTEXT), this.currency);
    }

    public Money scaled() {
        return new Money(this.amount.setScale(FINANCIAL_SCALE, RoundingMode.HALF_EVEN), this.currency);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "Other Money must not be null");
        if (this.currency != other.currency) {
            throw new IllegalArgumentException(
                "Currency mismatch: " + this.currency + " vs " + other.currency);
        }
    }
}
