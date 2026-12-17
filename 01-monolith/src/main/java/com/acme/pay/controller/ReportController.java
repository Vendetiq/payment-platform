package com.acme.pay.controller;

import com.acme.pay.entity.DailyMerchantStatsEntity;
import com.acme.pay.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    public record DailyReportResponse(
            String merchantId,
            LocalDate day,
            long paymentsCount,
            long completedAmountMinor,
            long refundedAmountMinor
    ) {}

    @GetMapping("/daily")
    public DailyReportResponse getDaily(@RequestParam String merchantId,
                                        @RequestParam(required = false)
                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now(ZoneOffset.UTC);
        DailyMerchantStatsEntity stats = reportService.getDailyStats(merchantId, targetDate);
        return new DailyReportResponse(
                stats.getMerchantId(), stats.getDay(), stats.getPaymentsCount(),
                stats.getCompletedAmountMinor(), stats.getRefundedAmountMinor()
        );
    }
}
