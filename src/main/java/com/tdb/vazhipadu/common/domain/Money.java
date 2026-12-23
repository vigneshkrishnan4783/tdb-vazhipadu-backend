package com.tdb.vazhipadu.common.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable monetary value object stored in exact minor units (paise).
 * Avoids floating-point rounding drift and guards against integer overflow.
 */
public record Money(long paise) {

    public static final Money ZERO = new Money(0L);
    private static final int PAISE_SCALE = 2;

    public Money {
        if (paise < 0) {
            throw new IllegalArgumentException("Monetary amount cannot be negative: " + paise);
        }
    }

    public static Money ofPaise(long paise) {
        return new Money(paise);
    }

    public static Money ofRupees(BigDecimal rupees) {
        Objects.requireNonNull(rupees, "Rupee amount must not be null");
        BigDecimal normalized = rupees.stripTrailingZeros();
        if (normalized.scale() > PAISE_SCALE) {
            throw new IllegalArgumentException("Amount cannot have more than 2 decimal places: " + rupees);
        }
        if (rupees.signum() < 0) {
            throw new IllegalArgumentException("Amount cannot be negative: " + rupees);
        }
        try {
            long paiseValue = rupees.movePointRight(PAISE_SCALE).longValueExact();
            return new Money(paiseValue);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Amount is out of supported range: " + rupees, ex);
        }
    }

    public Money plus(Money other) {
        Objects.requireNonNull(other, "Other Money must not be null");
        return new Money(Math.addExact(this.paise, other.paise));
    }

    public Money multiply(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative: " + quantity);
        }
        return new Money(Math.multiplyExact(this.paise, (long) quantity));
    }

    public BigDecimal toRupees() {
        return BigDecimal.valueOf(this.paise, PAISE_SCALE);
    }
}
