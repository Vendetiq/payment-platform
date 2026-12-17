package com.acme.pay.reporting.internal;

import com.acme.pay.payments.PaymentCompleted;
import com.acme.pay.payments.PaymentRefunded;
import com.acme.pay.reporting.DailyReportView;
import com.acme.pay.reporting.ReportingApi;
import com.acme.pay.shared.MerchantId;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Service
class StatsProjector implements ReportingApi {

    private final DailyMerchantStatsRepository repository;

    StatsProjector(DailyMerchantStatsRepository repository) {
        this.repository = repository;
    }

    @ApplicationModuleListener
    void on(PaymentCompleted event) {
        LocalDate day = LocalDate.ofInstant(event.completedAt(), ZoneOffset.UTC);
        String merchantId = event.merchantId().value();
        DailyMerchantStatsId id = new DailyMerchantStatsId(merchantId, day);
        DailyMerchantStatsEntity stats = repository.findById(id)
                .orElseGet(() -> new DailyMerchantStatsEntity(merchantId, day, 0, 0, 0));
        stats.setPaymentsCount(stats.getPaymentsCount() + 1);
        stats.setCompletedAmountMinor(stats.getCompletedAmountMinor() + event.amount().amountMinor());
        repository.save(stats);
    }

    @ApplicationModuleListener
    void on(PaymentRefunded event) {
        LocalDate day = LocalDate.ofInstant(event.originalCreatedAt(), ZoneOffset.UTC);
        String merchantId = event.merchantId().value();
        DailyMerchantStatsId id = new DailyMerchantStatsId(merchantId, day);
        DailyMerchantStatsEntity stats = repository.findById(id)
                .orElseGet(() -> new DailyMerchantStatsEntity(merchantId, day, 0, 0, 0));
        stats.setRefundedAmountMinor(stats.getRefundedAmountMinor() + event.amount().amountMinor());
        repository.save(stats);
    }

    @Override
    @Transactional(readOnly = true)
    public DailyReportView dailyReport(MerchantId merchantId, LocalDate day) {
        DailyMerchantStatsEntity stats = repository.findById(new DailyMerchantStatsId(merchantId.value(), day))
                .orElseGet(() -> new DailyMerchantStatsEntity(merchantId.value(), day, 0, 0, 0));
        return new DailyReportView(
                stats.getMerchantId(), stats.getDay(), stats.getPaymentsCount(),
                stats.getCompletedAmountMinor(), stats.getRefundedAmountMinor()
        );
    }
}
