package com.acme.pay.service;

import com.acme.pay.entity.FraudDecisionEntity;
import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.repository.FraudDecisionRepository;
import com.acme.pay.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class FraudService {

    private static final long MAX_AMOUNT_MINOR = 1_000_000L;
    private static final long MAX_VELOCITY_PER_MINUTE = 5L;

    private final FraudDecisionRepository fraudDecisionRepository;
    private final PaymentRepository paymentRepository;

    public FraudService(FraudDecisionRepository fraudDecisionRepository,
                        PaymentRepository paymentRepository) {
        this.fraudDecisionRepository = fraudDecisionRepository;
        this.paymentRepository = paymentRepository;
    }

    public boolean check(PaymentEntity payment) {
        String decision = "ACCEPT";
        String reason = "OK";

        if (payment.getAmountMinor() > MAX_AMOUNT_MINOR) {
            decision = "REJECT";
            reason = "AMOUNT_LIMIT";
        } else {
            Instant oneMinuteAgo = Instant.now().minus(1, ChronoUnit.MINUTES);
            long recentCount = paymentRepository.countByCardTokenAndCreatedAtAfter(
                    payment.getCardToken(), oneMinuteAgo);
            if (recentCount > MAX_VELOCITY_PER_MINUTE) {
                decision = "REJECT";
                reason = "VELOCITY";
            }
        }

        FraudDecisionEntity entity = new FraudDecisionEntity(
                UUID.randomUUID(),
                payment.getId(),
                decision,
                reason,
                Instant.now()
        );
        fraudDecisionRepository.save(entity);
        return "ACCEPT".equals(decision);
    }
}
