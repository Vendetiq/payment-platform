package com.acme.pay.payments;

import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;

public interface PaymentApi {
    PaymentView createPayment(MerchantId merchantId, Money amount, String cardToken);
    PaymentView getPayment(PaymentId id);
    PaymentView refundPayment(PaymentId id);
}
