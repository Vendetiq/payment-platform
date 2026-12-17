package com.acme.pay.provider;

import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;

public interface ProviderApi {
    AuthorizationResult authorize(PaymentId paymentId, Money amount, String cardToken);
    void refund(String providerRef, Money amount);
}
