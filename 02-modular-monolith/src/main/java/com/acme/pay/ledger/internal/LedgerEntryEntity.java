package com.acme.pay.ledger.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries", schema = "ledger")
public class LedgerEntryEntity {
    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(name = "account", nullable = false)
    private String account;

    @Column(name = "direction", nullable = false)
    private String direction;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3, columnDefinition = "char(3)")
    private String currency;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public LedgerEntryEntity() {}

    public LedgerEntryEntity(UUID id, UUID paymentId, String merchantId, String account,
                             String direction, long amountMinor, String currency, Instant createdAt) {
        this.id = id;
        this.paymentId = paymentId;
        this.merchantId = merchantId;
        this.account = account;
        this.direction = direction;
        this.amountMinor = amountMinor;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public String getMerchantId() { return merchantId; }
    public String getAccount() { return account; }
    public String getDirection() { return direction; }
    public long getAmountMinor() { return amountMinor; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
