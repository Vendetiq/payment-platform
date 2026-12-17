package com.acme.pay.ledger.internal;

import com.acme.pay.ledger.LedgerApi;
import com.acme.pay.shared.MerchantId;
import com.acme.pay.shared.Money;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/merchants")
class MerchantController {

    private final LedgerApi ledgerApi;

    MerchantController(LedgerApi ledgerApi) {
        this.ledgerApi = ledgerApi;
    }

    record BalanceResponse(String merchantId, String currency, long balanceMinor) {}

    @GetMapping("/{id}/balance")
    BalanceResponse getBalance(@PathVariable String id,
                               @RequestParam(defaultValue = "UAH") String currency) {
        Money bal = ledgerApi.balance(new MerchantId(id), currency);
        return new BalanceResponse(id, bal.currency(), bal.amountMinor());
    }
}
