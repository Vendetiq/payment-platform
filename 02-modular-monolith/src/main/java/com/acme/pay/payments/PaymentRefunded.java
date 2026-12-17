package com.acme.pay.payments;

import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;
import java.time.Instant;

public record PaymentRefunded(
        PaymentId paymentId,
        MerchantId merchantId,
        Money amount,
        Instant originalCreatedAt,
        Instant refundedAt
) {}
