package com.acme.pay.ledger.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, UUID> {
    List<LedgerEntryEntity> findByPaymentId(UUID paymentId);

    @Query("""
        SELECT COALESCE(SUM(
            CASE WHEN e.direction = 'CREDIT' THEN e.amountMinor
                 WHEN e.direction = 'DEBIT' THEN -e.amountMinor
                 ELSE 0 END
        ), 0)
        FROM LedgerEntryEntity e
        WHERE e.account = 'MERCHANT'
          AND e.merchantId = :merchantId
          AND e.currency = :currency
    """)
    long calculateMerchantBalance(@Param("merchantId") String merchantId, @Param("currency") String currency);
}
