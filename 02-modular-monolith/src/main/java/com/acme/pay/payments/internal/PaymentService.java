package com.acme.pay.payments.internal;

import com.acme.pay.fraud.FraudApi;
import com.acme.pay.fraud.FraudCheckRequest;
import com.acme.pay.fraud.FraudDecision;
import com.acme.pay.ledger.LedgerApi;
import com.acme.pay.payments.PaymentApi;
import com.acme.pay.payments.PaymentCompleted;
import com.acme.pay.payments.PaymentRefunded;
import com.acme.pay.payments.PaymentView;
import com.acme.pay.provider.AuthorizationResult;
import com.acme.pay.provider.ProviderApi;
import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
class PaymentService implements PaymentApi {

    private final PaymentRepository paymentRepository;
    private final FraudApi fraudApi;
    private final ProviderApi providerApi;
    private final LedgerApi ledgerApi;
    private final ApplicationEventPublisher events;

    PaymentService(PaymentRepository paymentRepository,
                   FraudApi fraudApi,
                   ProviderApi providerApi,
                   LedgerApi ledgerApi,
                   ApplicationEventPublisher events) {
        this.paymentRepository = paymentRepository;
        this.fraudApi = fraudApi;
        this.providerApi = providerApi;
        this.ledgerApi = ledgerApi;
        this.events = events;
    }

    @Override
    @Transactional
    public PaymentView createPayment(MerchantId merchantId, Money amount, String cardToken) {
        Instant now = Instant.now();
        PaymentId paymentId = PaymentId.newId();
        PaymentEntity payment = new PaymentEntity(
                paymentId.value(), merchantId.value(), amount.amountMinor(), amount.currency(),
                cardToken, "NEW", now, now
        );
        paymentRepository.save(payment);

        FraudDecision fraudDecision = fraudApi.check(
                new FraudCheckRequest(paymentId, merchantId, amount, cardToken)
        );
        if (!fraudDecision.accepted()) {
            payment.setStatus("FRAUD_REJECTED");
            payment.setUpdatedAt(Instant.now());
            return toView(paymentRepository.save(payment));
        }

        AuthorizationResult auth = providerApi.authorize(paymentId, amount, cardToken);
        if (!auth.authorized()) {
            payment.setStatus("DECLINED");
            payment.setUpdatedAt(Instant.now());
            return toView(paymentRepository.save(payment));
        }

        payment.setProviderRef(auth.providerRef());
        ledgerApi.recordCapture(paymentId, merchantId, amount);

        Instant completedAt = Instant.now();
        payment.setStatus("COMPLETED");
        payment.setUpdatedAt(completedAt);
        paymentRepository.save(payment);

        events.publishEvent(new PaymentCompleted(paymentId, merchantId, amount, completedAt));

        return toView(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentView getPayment(PaymentId id) {
        PaymentEntity entity = paymentRepository.findById(id.value())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        return toView(entity);
    }

    @Override
    @Transactional
    public PaymentView refundPayment(PaymentId id) {
        PaymentEntity payment = paymentRepository.findById(id.value())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));

        if (!"COMPLETED".equals(payment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund allowed only for COMPLETED payments, current status: " + payment.getStatus());
        }

        MerchantId merchantId = new MerchantId(payment.getMerchantId());
        Money amount = new Money(payment.getAmountMinor(), payment.getCurrency());

        providerApi.refund(payment.getProviderRef(), amount);
        ledgerApi.recordRefund(id, merchantId, amount);

        Instant refundedAt = Instant.now();
        payment.setStatus("REFUNDED");
        payment.setUpdatedAt(refundedAt);
        paymentRepository.save(payment);

        events.publishEvent(new PaymentRefunded(id, merchantId, amount, payment.getCreatedAt(), refundedAt));

        return toView(payment);
    }

    private PaymentView toView(PaymentEntity e) {
        return new PaymentView(
                e.getId(), e.getMerchantId(), e.getAmountMinor(), e.getCurrency(),
                e.getCardToken(), e.getStatus(), e.getProviderRef(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
