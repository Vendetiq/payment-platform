package com.acme.pay.provider.internal;

import com.acme.pay.provider.AuthorizationResult;
import com.acme.pay.provider.ProviderApi;
import com.acme.pay.provider.ProviderException;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class MockProviderClient implements ProviderApi {

    private final long latencyMs;

    MockProviderClient(@Value("${provider.latency-ms:200}") long latencyMs) {
        this.latencyMs = latencyMs;
    }

    @Override
    public AuthorizationResult authorize(PaymentId paymentId, Money amount, String cardToken) {
        return switch (cardToken) {
            case "tok_ok" -> AuthorizationResult.success("psp_" + UUID.randomUUID());
            case "tok_decline" -> AuthorizationResult.declined();
            case String s when s.startsWith("tok_slow") -> {
                try {
                    Thread.sleep(latencyMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ProviderException("Provider call interrupted");
                }
                yield AuthorizationResult.success("psp_slow_" + UUID.randomUUID());
            }
            case "tok_error" -> throw new ProviderException("External PSP returned 503 Service Unavailable");
            default -> AuthorizationResult.success("psp_" + UUID.randomUUID());
        };
    }

    @Override
    public void refund(String providerRef, Money amount) {
        // Mock PSP refund succeeds
    }
}
