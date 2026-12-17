package com.acme.pay;

import com.acme.pay.ledger.LedgerApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class AtomicityIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    LedgerApi ledgerApi;

    @Test
    void rollsBackEverythingWhenLedgerFailsAfterProviderAuthorization() {
        doThrow(new RuntimeException("Simulated DB failure in Ledger"))
                .when(ledgerApi).recordCapture(any(), any(), any());

        String merchantId = "atomic-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> req = Map.of(
                "merchantId", merchantId,
                "amountMinor", 5000,
                "currency", "UAH",
                "cardToken", "tok_ok"
        );

        var response = restTemplate.postForEntity("/api/payments", req, Map.class);
        assertThat(response.getStatusCode().is5xxServerError()).isTrue();

        Integer paymentsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payments.payments WHERE merchant_id = ?", Integer.class, merchantId);
        Integer fraudCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fraud.fraud_decisions", Integer.class);
        Integer ledgerCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ledger.ledger_entries", Integer.class);

        assertThat(paymentsCount).isZero();
        assertThat(fraudCount).isZero();
        assertThat(ledgerCount).isZero();
    }
}
