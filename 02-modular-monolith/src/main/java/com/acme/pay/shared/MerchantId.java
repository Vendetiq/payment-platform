package com.acme.pay.shared;

import java.util.Objects;

public record MerchantId(String value) {
    public MerchantId {
        Objects.requireNonNull(value, "MerchantId value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("MerchantId must not be blank");
        }
    }
}
