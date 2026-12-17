package com.acme.pay.notifications.internal;

import com.acme.pay.payments.PaymentCompleted;
import com.acme.pay.payments.PaymentRefunded;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
class PaymentNotificationListener {

    private final NotificationLogRepository repository;

    PaymentNotificationListener(NotificationLogRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    void on(PaymentCompleted event) {
        String payload = String.format(
                "{\"paymentId\":\"%s\",\"merchantId\":\"%s\",\"amountMinor\":%d,\"currency\":\"%s\"}",
                event.paymentId().value(), event.merchantId().value(),
                event.amount().amountMinor(), event.amount().currency()
        );
        repository.save(new NotificationLogEntity(
                UUID.randomUUID(), event.paymentId().value(), "PAYMENT_COMPLETED", payload, Instant.now()
        ));
    }

    @ApplicationModuleListener
    void on(PaymentRefunded event) {
        String payload = String.format(
                "{\"paymentId\":\"%s\",\"merchantId\":\"%s\",\"amountMinor\":%d,\"currency\":\"%s\"}",
                event.paymentId().value(), event.merchantId().value(),
                event.amount().amountMinor(), event.amount().currency()
        );
        repository.save(new NotificationLogEntity(
                UUID.randomUUID(), event.paymentId().value(), "PAYMENT_REFUNDED", payload, Instant.now()
        ));
    }
}
