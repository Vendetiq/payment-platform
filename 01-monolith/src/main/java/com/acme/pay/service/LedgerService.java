package com.acme.pay.service;

import com.acme.pay.entity.LedgerEntryEntity;
import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.repository.LedgerEntryRepository;
import com.acme.pay.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final PaymentRepository paymentRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository,
                         PaymentRepository paymentRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.paymentRepository = paymentRepository;
    }

    public void recordCapture(PaymentEntity payment) {
        Instant now = Instant.now();
        ledgerEntryRepository.save(new LedgerEntryEntity(
                UUID.randomUUID(), payment.getId(), "PLATFORM_CLEARING", "DEBIT",
                payment.getAmountMinor(), payment.getCurrency(), now
        ));
        ledgerEntryRepository.save(new LedgerEntryEntity(
                UUID.randomUUID(), payment.getId(), "MERCHANT", "CREDIT",
                payment.getAmountMinor(), payment.getCurrency(), now
        ));
    }

    public void recordRefund(PaymentEntity payment) {
        if (!paymentRepository.existsById(payment.getId())) {
            throw new IllegalStateException("Payment not found for refund");
        }
        Instant now = Instant.now();
        ledgerEntryRepository.save(new LedgerEntryEntity(
                UUID.randomUUID(), payment.getId(), "MERCHANT", "DEBIT",
                payment.getAmountMinor(), payment.getCurrency(), now
        ));
        ledgerEntryRepository.save(new LedgerEntryEntity(
                UUID.randomUUID(), payment.getId(), "PLATFORM_CLEARING", "CREDIT",
                payment.getAmountMinor(), payment.getCurrency(), now
        ));
    }

    public long getMerchantBalance(String merchantId, String currency) {
        return ledgerEntryRepository.calculateMerchantBalance(merchantId, currency);
    }
}
