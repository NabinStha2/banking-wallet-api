package com.nabin.bankingwallet.transaction.service;

import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.account.service.AccountRules;
import com.nabin.bankingwallet.account.service.AccountService;
import com.nabin.bankingwallet.audit.service.AuditService;
import com.nabin.bankingwallet.common.exception.BusinessException;
import com.nabin.bankingwallet.common.exception.IdempotencyConflictException;
import com.nabin.bankingwallet.common.util.MoneyUtils;
import com.nabin.bankingwallet.idempotency.service.IdempotencyService;
import com.nabin.bankingwallet.idempotency.service.IdempotencyUtils;
import com.nabin.bankingwallet.transaction.TransactionType;
import com.nabin.bankingwallet.transaction.dto.request.MoneyRequest;
import com.nabin.bankingwallet.transaction.dto.response.TransactionResponse;
import com.nabin.bankingwallet.transaction.entity.Transaction;
import com.nabin.bankingwallet.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final AccountRules accountRules;
    private final IdempotencyService idempotencyService;
    private final IdempotencyUtils idempotencyUtils;
    private final AuditService auditService;
    private final Environment environment;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse deposit(Long userId, Long accountId, MoneyRequest moneyRequest,
                                       String idempotencyKey) {
        if (!environment.matchesProfiles("demo-funding & !prod")) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FUNDING_DISABLED",
                    "Direct deposits require the demo funding profile");
        }
        return post(userId, accountId, moneyRequest, idempotencyKey, TransactionType.DEPOSIT,
                    () -> executeDeposit(userId, accountId, moneyRequest));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse withdraw(Long userId, Long accountId, MoneyRequest moneyRequest,
                                        String idempotencyKey) {
        return post(userId, accountId, moneyRequest, idempotencyKey, TransactionType.WITHDRAWAL,
                () -> executeWithdraw(userId, accountId, moneyRequest));
    }

    private TransactionResponse post(Long userId, Long accountId, MoneyRequest request, String key,
                                     TransactionType type,
                                     IdempotencyService.IdempotentWork<TransactionResponse> work) {
        TransactionResponse result = idempotencyService.execute(userId, key,
                idempotencyUtils.generateHash(request), TransactionResponse.class, work);
        // Legacy rows also store the account and operation in their committed response.
        if (!accountId.equals(result.accountId()) || result.type() != type) {
            throw new IdempotencyConflictException("HASH_MISMATCH",
                    "Idempotency key already used for a different account or operation");
        }
        return result;
    }

    /** The actual deposit logic. Runs inside the idempotency transaction. */
    private TransactionResponse executeDeposit(Long userId, Long accountId, MoneyRequest moneyRequest) {
        BigDecimal amount = MoneyUtils.normalize(moneyRequest.amount());
        Account account = accountService.getOwnedForUpdate(accountId, userId);
        accountRules.assertActive(account);

        account.setBalance(account
                                   .getBalance()
                                   .add(amount));

        Transaction entry = Transaction.of(account, TransactionType.DEPOSIT, amount, null, UUID
                .randomUUID()
                .toString(), moneyRequest.description());

        TransactionResponse response = TransactionResponse.fromTransaction(transactionRepository.save(entry));

        auditService.record(userId, "DEPOSIT", "Transaction", String.valueOf(response.id()),
                            "amount=" + amount + ",accountId=" + accountId);

        return response;
    }

    /** The actual withdrawal logic. Runs inside the idempotency transaction. */
    private TransactionResponse executeWithdraw(Long userId, Long accountId, MoneyRequest moneyRequest) {
        BigDecimal amount = MoneyUtils.normalize(moneyRequest.amount());
        Account account = accountService.getOwnedForUpdate(accountId, userId);

        accountRules.assertActive(account);
        accountRules.assertSufficientFunds(account, amount);
        accountRules.assertDailyLimitNotExceeded(account, amount);

        account.setBalance(account
                                   .getBalance()
                                   .subtract(amount));

        Transaction entry = Transaction.of(account, TransactionType.WITHDRAWAL, amount, null, UUID
                .randomUUID()
                .toString(), moneyRequest.description());

        TransactionResponse response = TransactionResponse.fromTransaction(transactionRepository.save(entry));

        auditService.record(userId, "WITHDRAWAL", "Transaction", String.valueOf(response.id()),
                            "amount=" + amount + ",accountId=" + accountId);

        return response;
    }
}
