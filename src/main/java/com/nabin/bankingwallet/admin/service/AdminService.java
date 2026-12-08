package com.nabin.bankingwallet.admin.service;

import com.nabin.bankingwallet.account.dto.response.AccountResponse;
import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.account.repository.AccountRepository;
import com.nabin.bankingwallet.audit.service.AuditService;
import com.nabin.bankingwallet.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AccountRepository accounts;
    private final AuditService auditService;

    @Transactional
    public AccountResponse setFrozen(Long accountId, boolean frozen, Long adminUserId,
                                     String reason) {
        Account account = accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (account.isFrozen() != frozen) {
            if (frozen) {
                account.freeze(adminUserId);
            } else {
                account.unfreeze();
            }
            auditService.record(adminUserId, frozen ? "ACCOUNT_FROZEN" : "ACCOUNT_UNFROZEN",
                    "Account", accountId.toString(), reason);
        }
        return AccountResponse.fromAccount(account);
    }
}
