package com.acme.pay.reporting.internal;

import com.acme.pay.reporting.DailyReportView;
import com.acme.pay.reporting.ReportingApi;
import com.acme.pay.shared.MerchantId;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/reports")
class ReportController {

    private final ReportingApi reportingApi;

    ReportController(ReportingApi reportingApi) {
        this.reportingApi = reportingApi;
    }

    @GetMapping("/daily")
    DailyReportView getDaily(@RequestParam String merchantId,
                             @RequestParam(required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now(ZoneOffset.UTC);
        return reportingApi.dailyReport(new MerchantId(merchantId), targetDate);
    }
}
