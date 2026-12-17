package com.acme.pay.repository;

import com.acme.pay.entity.DailyMerchantStatsEntity;
import com.acme.pay.entity.DailyMerchantStatsId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyMerchantStatsRepository extends JpaRepository<DailyMerchantStatsEntity, DailyMerchantStatsId> {
}
