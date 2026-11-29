package com.nabin.bankingwallet.transaction;

import com.nabin.bankingwallet.audit.AuditService;
import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.transaction.dto.request.MoneyRequest;
import com.nabin.bankingwallet.transaction.dto.response.TransactionResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
@RequiredArgsConstructor
public class TransactionController {
    private final TransactionService transactionService;
    private final AuditService auditService;

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @AuthenticationPrincipal
            UserPrincipal principal,
            @org.springframework.web.bind.annotation.PathVariable
            Long accountId,
            @Valid
            @RequestBody
            MoneyRequest moneyRequest,
            @RequestHeader(name = "Idempotency-Key", required = false)
            String idempotencyKey) {
        TransactionResponse response = transactionService.deposit(principal.getId(), accountId, moneyRequest, idempotencyKey);

        auditService.record(principal.getId(), "DEPOSIT", "Transaction", String.valueOf(response.id()),
                "Deposit of " + moneyRequest.amount() + " to account " + accountId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @AuthenticationPrincipal
            UserPrincipal principal,
            @org.springframework.web.bind.annotation.PathVariable
            Long accountId,
            @Valid
            @RequestBody
            MoneyRequest moneyRequest,
            @RequestHeader(name = "Idempotency-Key", required = false)
            String idempotencyKey) {
        TransactionResponse response = transactionService.withdraw(principal.getId(), accountId, moneyRequest, idempotencyKey);

        auditService.record(principal.getId(), "WITHDRAWAL", "Transaction", String.valueOf(response.id()),
                "Withdrawal of " + moneyRequest.amount() + " from account " + accountId);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}