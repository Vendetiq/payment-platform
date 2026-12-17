package com.acme.pay.payments.internal;

import com.acme.pay.payments.PaymentApi;
import com.acme.pay.payments.PaymentView;
import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import com.acme.pay.shared.PaymentId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
class PaymentController {

    private final PaymentApi paymentApi;

    PaymentController(PaymentApi paymentApi) {
        this.paymentApi = paymentApi;
    }

    record CreatePaymentRequest(
            @NotBlank String merchantId,
            @Min(1) long amountMinor,
            @NotBlank @Size(min = 3, max = 3) String currency,
            @NotBlank String cardToken
    ) {}

    @PostMapping
    ResponseEntity<PaymentView> create(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentView view = paymentApi.createPayment(
                new MerchantId(request.merchantId()),
                new Money(request.amountMinor(), request.currency()),
                request.cardToken()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @GetMapping("/{id}")
    PaymentView get(@PathVariable UUID id) {
        return paymentApi.getPayment(new PaymentId(id));
    }

    @PostMapping("/{id}/refund")
    PaymentView refund(@PathVariable UUID id) {
        return paymentApi.refundPayment(new PaymentId(id));
    }
}
