package com.acme.pay.reporting.internal;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "daily_merchant_stats", schema = "reporting")
@IdClass(DailyMerchantStatsId.class)
public class DailyMerchantStatsEntity {
    @Id
    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Id
    @Column(name = "day", nullable = false)
    private LocalDate day;

    @Column(name = "payments_count", nullable = false)
    private long paymentsCount;

    @Column(name = "completed_amount_minor", nullable = false)
    private long completedAmountMinor;

    @Column(name = "refunded_amount_minor", nullable = false)
    private long refundedAmountMinor;

    public DailyMerchantStatsEntity() {}

    public DailyMerchantStatsEntity(String merchantId, LocalDate day, long paymentsCount,
                                    long completedAmountMinor, long refundedAmountMinor) {
        this.merchantId = merchantId;
        this.day = day;
        this.paymentsCount = paymentsCount;
        this.completedAmountMinor = completedAmountMinor;
        this.refundedAmountMinor = refundedAmountMinor;
    }

    public String getMerchantId() { return merchantId; }
    public LocalDate getDay() { return day; }
    public long getPaymentsCount() { return paymentsCount; }
    public void setPaymentsCount(long paymentsCount) { this.paymentsCount = paymentsCount; }
    public long getCompletedAmountMinor() { return completedAmountMinor; }
    public void setCompletedAmountMinor(long completedAmountMinor) { this.completedAmountMinor = completedAmountMinor; }
    public long getRefundedAmountMinor() { return refundedAmountMinor; }
    public void setRefundedAmountMinor(long refundedAmountMinor) { this.refundedAmountMinor = refundedAmountMinor; }
}
