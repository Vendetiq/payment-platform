package com.acme.pay.service;

import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.provider.MockProviderClient;
import com.acme.pay.repository.PaymentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final FraudService fraudService;
    private final MockProviderClient providerClient;
    private final LedgerService ledgerService;
    private final NotificationService notificationService;
    private final ReportService reportService;

    public PaymentService(PaymentRepository paymentRepository,
                          FraudService fraudService,
                          MockProviderClient providerClient,
                          LedgerService ledgerService,
                          NotificationService notificationService,
                          ReportService reportService) {
        this.paymentRepository = paymentRepository;
        this.fraudService = fraudService;
        this.providerClient = providerClient;
        this.ledgerService = ledgerService;
        this.notificationService = notificationService;
        this.reportService = reportService;
    }

    @Transactional
    public PaymentEntity createPayment(String merchantId, long amountMinor, String currency, String cardToken) {
        Instant now = Instant.now();
        PaymentEntity payment = new PaymentEntity(
                UUID.randomUUID(), merchantId, amountMinor, currency.toUpperCase(),
                cardToken, "NEW", now, now
        );
        paymentRepository.save(payment);

        if (!fraudService.check(payment)) {
            payment.setStatus("FRAUD_REJECTED");
            payment.setUpdatedAt(Instant.now());
            return paymentRepository.save(payment);
        }

        Optional<String> providerRef = providerClient.authorize(
                payment.getId(), payment.getAmountMinor(), payment.getCurrency(), payment.getCardToken()
        );

        if (providerRef.isEmpty()) {
            payment.setStatus("DECLINED");
            payment.setUpdatedAt(Instant.now());
            return paymentRepository.save(payment);
        }

        payment.setProviderRef(providerRef.get());
        ledgerService.recordCapture(payment);

        payment.setStatus("COMPLETED");
        payment.setUpdatedAt(Instant.now());
        paymentRepository.save(payment);

        notificationService.notifyMerchant(payment, "PAYMENT_COMPLETED");
        reportService.onPaymentCompleted(payment);

        return payment;
    }

    @Transactional(readOnly = true)
    public PaymentEntity getPayment(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
    }

    @Transactional
    public PaymentEntity refundPayment(UUID id) {
        PaymentEntity payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));

        if (!"COMPLETED".equals(payment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund allowed only for COMPLETED payments, current status: " + payment.getStatus());
        }

        providerClient.refund(payment.getProviderRef(), payment.getAmountMinor(), payment.getCurrency());
        ledgerService.recordRefund(payment);

        payment.setStatus("REFUNDED");
        payment.setUpdatedAt(Instant.now());
        paymentRepository.save(payment);

        notificationService.notifyMerchant(payment, "PAYMENT_REFUNDED");
        reportService.onPaymentRefunded(payment);

        return payment;
    }
}
