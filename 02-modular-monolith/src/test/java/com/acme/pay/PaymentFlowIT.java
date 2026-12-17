package com.acme.pay;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class PaymentFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void fullPaymentLifecycleAndEventualReporting() {
        String merchantId = "m-" + UUID.randomUUID().toString().substring(0, 8);

        // 1. tok_ok -> COMPLETED, 2 ledger entries, balance increases
        Map<String, Object> okReq = Map.of(
                "merchantId", merchantId,
                "amountMinor", 2500,
                "currency", "UAH",
                "cardToken", "tok_ok"
        );
        ResponseEntity<Map> createRes = restTemplate.postForEntity("/api/payments", okReq, Map.class);
        assertThat(createRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createRes.getBody()).isNotNull();
        assertThat(createRes.getBody().get("status")).isEqualTo("COMPLETED");
        UUID paymentId = UUID.fromString(createRes.getBody().get("id").toString());

        // 1b. GET /api/payments/{id} -> 200 and unknown -> 404
        ResponseEntity<Map> getRes = restTemplate.getForEntity("/api/payments/{id}", Map.class, paymentId);
        assertThat(getRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getRes.getBody().get("status")).isEqualTo("COMPLETED");

        ResponseEntity<Map> notFoundRes = restTemplate.getForEntity(
                "/api/payments/{id}", Map.class, UUID.randomUUID());
        assertThat(notFoundRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        Integer entries = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ledger.ledger_entries WHERE payment_id = ?", Integer.class, paymentId);
        assertThat(entries).isEqualTo(2);

        ResponseEntity<Map> balRes = restTemplate.getForEntity(
                "/api/merchants/{id}/balance?currency=UAH", Map.class, merchantId);
        assertThat(balRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) balRes.getBody().get("balanceMinor")).longValue()).isEqualTo(2500L);

        // 2. tok_decline -> DECLINED
        Map<String, Object> declineReq = Map.of(
                "merchantId", merchantId,
                "amountMinor", 1000,
                "currency", "UAH",
                "cardToken", "tok_decline"
        );
        ResponseEntity<Map> declineRes = restTemplate.postForEntity("/api/payments", declineReq, Map.class);
        assertThat(declineRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(declineRes.getBody().get("status")).isEqualTo("DECLINED");

        // 3. Amount > 1_000_000 -> FRAUD_REJECTED
        Map<String, Object> fraudReq = Map.of(
                "merchantId", merchantId,
                "amountMinor", 1_500_000,
                "currency", "UAH",
                "cardToken", "tok_ok"
        );
        ResponseEntity<Map> fraudRes = restTemplate.postForEntity("/api/payments", fraudReq, Map.class);
        assertThat(fraudRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(fraudRes.getBody().get("status")).isEqualTo("FRAUD_REJECTED");

        // 4. tok_error -> 5xx, payment NOT persisted
        Integer countBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payments.payments WHERE merchant_id = ?", Integer.class, merchantId);
        Map<String, Object> errorReq = Map.of(
                "merchantId", merchantId,
                "amountMinor", 500,
                "currency", "UAH",
                "cardToken", "tok_error"
        );
        ResponseEntity<Map> errorRes = restTemplate.postForEntity("/api/payments", errorReq, Map.class);
        assertThat(errorRes.getStatusCode().is5xxServerError()).isTrue();
        Integer countAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payments.payments WHERE merchant_id = ?", Integer.class, merchantId);
        assertThat(countAfter).isEqualTo(countBefore);

        // 5. Invalid body -> 400
        Map<String, Object> badReq = Map.of(
                "merchantId", "",
                "amountMinor", -5,
                "currency", "UA",
                "cardToken", "tok_ok"
        );
        ResponseEntity<Map> badRes = restTemplate.postForEntity("/api/payments", badReq, Map.class);
        assertThat(badRes.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // 6. Refund COMPLETED -> REFUNDED; second refund -> 409
        ResponseEntity<Map> refundRes = restTemplate.postForEntity(
                "/api/payments/{id}/refund", null, Map.class, paymentId);
        assertThat(refundRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refundRes.getBody().get("status")).isEqualTo("REFUNDED");

        ResponseEntity<Map> secondRefundRes = restTemplate.postForEntity(
                "/api/payments/{id}/refund", null, Map.class, paymentId);
        assertThat(secondRefundRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // 7. Daily report & notifications (eventually consistent via @ApplicationModuleListener -> Awaitility)
        String today = LocalDate.now(ZoneOffset.UTC).toString();
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            ResponseEntity<Map> reportRes = restTemplate.getForEntity(
                    "/api/reports/daily?merchantId={m}&date={d}", Map.class, merchantId, today);
            assertThat(reportRes.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(((Number) reportRes.getBody().get("paymentsCount")).longValue()).isEqualTo(1L);
            assertThat(((Number) reportRes.getBody().get("completedAmountMinor")).longValue()).isEqualTo(2500L);
            assertThat(((Number) reportRes.getBody().get("refundedAmountMinor")).longValue()).isEqualTo(2500L);

            Integer notifCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM notifications.notification_log WHERE payment_id = ?",
                    Integer.class, paymentId);
            assertThat(notifCount).isEqualTo(2);
        });

        // 8. VELOCITY rule: 6th attempt with same unique card token -> FRAUD_REJECTED
        String velToken = "tok_vel_" + UUID.randomUUID().toString().substring(0, 6);
        String velMerchant = "vel-" + UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < 5; i++) {
            Map<String, Object> req = Map.of(
                    "merchantId", velMerchant,
                    "amountMinor", 100,
                    "currency", "UAH",
                    "cardToken", velToken
            );
            ResponseEntity<Map> res = restTemplate.postForEntity("/api/payments", req, Map.class);
            assertThat(res.getBody().get("status")).isEqualTo("COMPLETED");
        }
        Map<String, Object> sixthReq = Map.of(
                "merchantId", velMerchant,
                "amountMinor", 100,
                "currency", "UAH",
                "cardToken", velToken
        );
        ResponseEntity<Map> sixthRes = restTemplate.postForEntity("/api/payments", sixthReq, Map.class);
        assertThat(sixthRes.getBody().get("status")).isEqualTo("FRAUD_REJECTED");
    }
}
