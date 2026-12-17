package com.acme.pay.service;

import com.acme.pay.entity.DailyMerchantStatsEntity;
import com.acme.pay.entity.DailyMerchantStatsId;
import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.repository.DailyMerchantStatsRepository;
import com.acme.pay.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Service
public class ReportService {

    private final DailyMerchantStatsRepository statsRepository;
    private final PaymentRepository paymentRepository;

    public ReportService(DailyMerchantStatsRepository statsRepository,
                         PaymentRepository paymentRepository) {
        this.statsRepository = statsRepository;
        this.paymentRepository = paymentRepository;
    }

    public void onPaymentCompleted(PaymentEntity payment) {
        LocalDate day = LocalDate.ofInstant(payment.getCreatedAt(), ZoneOffset.UTC);
        DailyMerchantStatsId id = new DailyMerchantStatsId(payment.getMerchantId(), day);
        DailyMerchantStatsEntity stats = statsRepository.findById(id)
                .orElseGet(() -> new DailyMerchantStatsEntity(payment.getMerchantId(), day, 0, 0, 0));
        stats.setPaymentsCount(stats.getPaymentsCount() + 1);
        stats.setCompletedAmountMinor(stats.getCompletedAmountMinor() + payment.getAmountMinor());
        statsRepository.save(stats);
    }

    public void onPaymentRefunded(PaymentEntity payment) {
        LocalDate day = LocalDate.ofInstant(payment.getCreatedAt(), ZoneOffset.UTC);
        DailyMerchantStatsId id = new DailyMerchantStatsId(payment.getMerchantId(), day);
        DailyMerchantStatsEntity stats = statsRepository.findById(id)
                .orElseGet(() -> new DailyMerchantStatsEntity(payment.getMerchantId(), day, 0, 0, 0));
        stats.setRefundedAmountMinor(stats.getRefundedAmountMinor() + payment.getAmountMinor());
        statsRepository.save(stats);
    }

    public DailyMerchantStatsEntity getDailyStats(String merchantId, LocalDate day) {
        return statsRepository.findById(new DailyMerchantStatsId(merchantId, day))
                .orElseGet(() -> new DailyMerchantStatsEntity(merchantId, day, 0, 0, 0));
    }
}
