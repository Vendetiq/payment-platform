package com.acme.pay.reporting.internal;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

public class DailyMerchantStatsId implements Serializable {
    private String merchantId;
    private LocalDate day;

    public DailyMerchantStatsId() {}

    public DailyMerchantStatsId(String merchantId, LocalDate day) {
        this.merchantId = merchantId;
        this.day = day;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DailyMerchantStatsId that)) return false;
        return Objects.equals(merchantId, that.merchantId) && Objects.equals(day, that.day);
    }

    @Override
    public int hashCode() {
        return Objects.hash(merchantId, day);
    }
}
