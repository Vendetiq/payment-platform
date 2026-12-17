package com.acme.pay.fraud.internal;

import com.acme.pay.fraud.FraudApi;
import com.acme.pay.fraud.FraudCheckRequest;
import com.acme.pay.fraud.FraudDecision;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
class FraudService implements FraudApi {

    private static final long MAX_AMOUNT_MINOR = 1_000_000L;
    private static final long MAX_VELOCITY_PER_MINUTE = 5L;

    private final FraudDecisionRepository repository;

    FraudService(FraudDecisionRepository repository) {
        this.repository = repository;
    }

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        FraudDecision decision;
        if (request.amount().amountMinor() > MAX_AMOUNT_MINOR) {
            decision = FraudDecision.reject("AMOUNT_LIMIT");
        } else {
            Instant oneMinuteAgo = Instant.now().minus(1, ChronoUnit.MINUTES);
            long recentAttempts = repository.countByCardTokenAndCreatedAtAfter(request.cardToken(), oneMinuteAgo);
            if (recentAttempts >= MAX_VELOCITY_PER_MINUTE) {
                decision = FraudDecision.reject("VELOCITY");
            } else {
                decision = FraudDecision.accept();
            }
        }

        repository.save(new FraudDecisionEntity(
                UUID.randomUUID(),
                request.paymentId().value(),
                request.cardToken(),
                decision.accepted() ? "ACCEPT" : "REJECT",
                decision.reason(),
                Instant.now()
        ));
        return decision;
    }
}
