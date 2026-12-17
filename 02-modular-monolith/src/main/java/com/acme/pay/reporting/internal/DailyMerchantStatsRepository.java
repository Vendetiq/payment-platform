package com.acme.pay.reporting.internal;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyMerchantStatsRepository extends JpaRepository<DailyMerchantStatsEntity, DailyMerchantStatsId> {
}
