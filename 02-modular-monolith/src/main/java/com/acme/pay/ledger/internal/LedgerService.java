package com.acme.pay.ledger.internal;

import com.acme.pay.ledger.LedgerApi;
import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class LedgerService implements LedgerApi {

    private final LedgerEntryRepository repository;

    public LedgerService(LedgerEntryRepository repository) {
        this.repository = repository;
    }

    @Override
    public void recordCapture(PaymentId paymentId, MerchantId merchantId, Money amount) {
        Instant now = Instant.now();
        repository.save(new LedgerEntryEntity(
                UUID.randomUUID(), paymentId.value(), merchantId.value(),
                "PLATFORM_CLEARING", "DEBIT", amount.amountMinor(), amount.currency(), now
        ));
        repository.save(new LedgerEntryEntity(
                UUID.randomUUID(), paymentId.value(), merchantId.value(),
                "MERCHANT", "CREDIT", amount.amountMinor(), amount.currency(), now
        ));
    }

    @Override
    public void recordRefund(PaymentId paymentId, MerchantId merchantId, Money amount) {
        Instant now = Instant.now();
        repository.save(new LedgerEntryEntity(
                UUID.randomUUID(), paymentId.value(), merchantId.value(),
                "MERCHANT", "DEBIT", amount.amountMinor(), amount.currency(), now
        ));
        repository.save(new LedgerEntryEntity(
                UUID.randomUUID(), paymentId.value(), merchantId.value(),
                "PLATFORM_CLEARING", "CREDIT", amount.amountMinor(), amount.currency(), now
        ));
    }

    @Override
    public Money balance(MerchantId merchantId, String currency) {
        String normalizedCurrency = currency.toUpperCase();
        long bal = repository.calculateMerchantBalance(merchantId.value(), normalizedCurrency);
        return new Money(bal, normalizedCurrency);
    }
}
