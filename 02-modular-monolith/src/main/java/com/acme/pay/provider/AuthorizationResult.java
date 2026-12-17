package com.acme.pay.provider;

public record AuthorizationResult(boolean authorized, String providerRef) {
    public static AuthorizationResult success(String providerRef) {
        return new AuthorizationResult(true, providerRef);
    }

    public static AuthorizationResult declined() {
        return new AuthorizationResult(false, null);
    }
}
