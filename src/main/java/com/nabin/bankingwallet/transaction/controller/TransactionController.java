package com.nabin.bankingwallet.transaction.controller;

import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.transaction.dto.request.MoneyRequest;
import com.nabin.bankingwallet.transaction.dto.response.TransactionResponse;
import com.nabin.bankingwallet.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
@RequiredArgsConstructor
public class TransactionController {
    private final TransactionService transactionService;

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal
            UserPrincipal principal,
            @org.springframework.web.bind.annotation.PathVariable
            Long accountId,
            @Valid
            @RequestBody
            MoneyRequest moneyRequest,
            @RequestHeader("Idempotency-Key")
            String idempotencyKey) {
        TransactionResponse response = transactionService.withdraw(principal.getId(), accountId,
                                                                   moneyRequest, idempotencyKey);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
