package com.nabin.bankingwallet.transaction.controller;

import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.transaction.dto.request.MoneyRequest;
import com.nabin.bankingwallet.transaction.dto.response.TransactionResponse;
import com.nabin.bankingwallet.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
@Profile("demo-funding & !prod")
@RequiredArgsConstructor
public class DemoFundingTransactionController {

    private final TransactionService transactionService;

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal
            UserPrincipal principal,
            @PathVariable("accountId")
            Long accountId,
            @Valid
            @RequestBody
            MoneyRequest moneyRequest,
            @RequestHeader("Idempotency-Key")
            String idempotencyKey) {
        TransactionResponse response = transactionService.deposit(principal.getId(), accountId,
                                                                  moneyRequest, idempotencyKey);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


}
