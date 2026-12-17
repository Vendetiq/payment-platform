package com.acme.pay.service;

import com.acme.pay.entity.NotificationLogEntity;
import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.repository.NotificationLogRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationLogRepository notificationLogRepository;

    public NotificationService(NotificationLogRepository notificationLogRepository) {
        this.notificationLogRepository = notificationLogRepository;
    }

    public void notifyMerchant(PaymentEntity payment, String eventType) {
        String payload = String.format(
                "{\"paymentId\":\"%s\",\"merchantId\":\"%s\",\"amountMinor\":%d,\"status\":\"%s\"}",
                payment.getId(), payment.getMerchantId(), payment.getAmountMinor(), payment.getStatus()
        );
        notificationLogRepository.save(new NotificationLogEntity(
                UUID.randomUUID(),
                payment.getId(),
                eventType,
                payload,
                Instant.now()
        ));
    }
}
