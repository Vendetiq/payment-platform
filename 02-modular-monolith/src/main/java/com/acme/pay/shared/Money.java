package com.acme.pay.shared;

import java.util.Objects;

public record Money(long amountMinor, String currency) {
    public Money {
        Objects.requireNonNull(currency, "Currency must not be null");
        if (currency.length() != 3) {
            throw new IllegalArgumentException("Currency must be a 3-letter ISO code");
        }
        currency = currency.toUpperCase();
    }

    public static Money zero(String currency) {
        return new Money(0L, currency);
    }
}
