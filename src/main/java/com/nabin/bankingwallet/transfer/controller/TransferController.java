package com.nabin.bankingwallet.transfer.controller;

import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.transfer.dto.request.TransferRequest;
import com.nabin.bankingwallet.transfer.dto.response.TransferResponse;
import com.nabin.bankingwallet.transfer.service.TransferService;
import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
public class TransferController {
    private final TransferService transferService;

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @AuthenticationPrincipal
            UserPrincipal principal,
            @Valid
            @RequestBody
            TransferRequest transferRequest,
            @RequestHeader("Idempotency-Key")
            String idempotencyKey
    ) {
        TransferResponse response = transferService.transfer(principal.getId(), transferRequest, idempotencyKey);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
