package com.acme.pay.provider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Optional;
import java.util.UUID;

@Component
public class MockProviderClient {

    private final long latencyMs;

    public MockProviderClient(@Value("${provider.latency-ms:200}") long latencyMs) {
        this.latencyMs = latencyMs;
    }

    public Optional<String> authorize(UUID paymentId, long amountMinor, String currency, String cardToken) {
        return switch (cardToken) {
            case "tok_ok" -> Optional.of("psp_" + UUID.randomUUID());
            case "tok_decline" -> Optional.empty();
            case String s when s.startsWith("tok_slow") -> {
                try {
                    Thread.sleep(latencyMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Provider call interrupted", e);
                }
                yield Optional.of("psp_slow_" + UUID.randomUUID());
            }
            case "tok_error" -> throw new RuntimeException("External PSP returned 503 Service Unavailable");
            default -> Optional.of("psp_" + UUID.randomUUID());
        };
    }

    public void refund(String providerRef, long amountMinor, String currency) {
        // Mock refund always succeeds for completed payments
    }
}
