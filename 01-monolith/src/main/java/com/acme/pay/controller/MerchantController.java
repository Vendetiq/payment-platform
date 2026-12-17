package com.acme.pay.controller;

import com.acme.pay.service.LedgerService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/merchants")
public class MerchantController {

    private final LedgerService ledgerService;

    public MerchantController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    public record BalanceResponse(String merchantId, String currency, long balanceMinor) {}

    @GetMapping("/{id}/balance")
    public BalanceResponse getBalance(@PathVariable String id,
                                      @RequestParam(defaultValue = "UAH") String currency) {
        long balance = ledgerService.getMerchantBalance(id, currency.toUpperCase());
        return new BalanceResponse(id, currency.toUpperCase(), balance);
    }
}
