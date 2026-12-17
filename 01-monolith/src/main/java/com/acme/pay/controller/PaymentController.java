package com.acme.pay.controller;

import com.acme.pay.entity.PaymentEntity;
import com.acme.pay.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    public record CreatePaymentRequest(
            @NotBlank String merchantId,
            @Min(1) long amountMinor,
            @NotBlank @Size(min = 3, max = 3) String currency,
            @NotBlank String cardToken
    ) {}

    public record PaymentResponse(
            UUID id,
            String merchantId,
            long amountMinor,
            String currency,
            String cardToken,
            String status,
            String providerRef,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static PaymentResponse from(PaymentEntity e) {
            return new PaymentResponse(
                    e.getId(), e.getMerchantId(), e.getAmountMinor(), e.getCurrency(),
                    e.getCardToken(), e.getStatus(), e.getProviderRef(), e.getCreatedAt(), e.getUpdatedAt()
            );
        }
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> create(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentEntity created = paymentService.createPayment(
                request.merchantId(), request.amountMinor(), request.currency(), request.cardToken()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(PaymentResponse.from(created));
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable UUID id) {
        return PaymentResponse.from(paymentService.getPayment(id));
    }

    @PostMapping("/{id}/refund")
    public PaymentResponse refund(@PathVariable UUID id) {
        return PaymentResponse.from(paymentService.refundPayment(id));
    }
}
