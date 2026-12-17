package com.acme.pay.fraud;

public record FraudDecision(boolean accepted, String reason) {
    public static FraudDecision accept() {
        return new FraudDecision(true, "OK");
    }

    public static FraudDecision reject(String reason) {
        return new FraudDecision(false, reason);
    }
}
