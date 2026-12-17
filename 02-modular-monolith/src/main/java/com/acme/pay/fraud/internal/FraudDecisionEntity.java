package com.acme.pay.fraud.internal;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "fraud_decisions", schema = "fraud")
public class FraudDecisionEntity {
    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "card_token", nullable = false)
    private String cardToken;

    @Column(name = "decision", nullable = false)
    private String decision;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public FraudDecisionEntity() {}

    public FraudDecisionEntity(UUID id, UUID paymentId, String cardToken,
                               String decision, String reason, Instant createdAt) {
        this.id = id;
        this.paymentId = paymentId;
        this.cardToken = cardToken;
        this.decision = decision;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public String getCardToken() { return cardToken; }
    public String getDecision() { return decision; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
