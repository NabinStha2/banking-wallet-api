package com.nabin.bankingwallet.account.service;

import com.nabin.bankingwallet.account.dto.request.CreateAccountRequest;
import com.nabin.bankingwallet.account.dto.response.AccountResponse;
import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.account.repository.AccountRepository;
import com.nabin.bankingwallet.audit.service.AuditService;
import com.nabin.bankingwallet.common.exception.ResourceNotFoundException;
import com.nabin.bankingwallet.common.util.AccountNumberGenerator;
import com.nabin.bankingwallet.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final AccountNumberGenerator accountNumberGenerator;
    private final AuditService auditService;

    @Transactional
    public AccountResponse createAccount(Long userId, CreateAccountRequest createAccountRequest) {
        Account account = new Account();
        account.setCurrency(createAccountRequest.currency());
        account.setUser(userRepository.getReferenceById(userId));

        String number = accountNumberGenerator.generateUniqueNumber(
                accountRepository::existsByAccountNumber);

        account.setAccountNumber(number);

        accountRepository.save(account);

        auditService.record(userId, "ACCOUNT_CREATED", "Account", String.valueOf(account.getId()),
                            "currency=" + account.getCurrency());

        return AccountResponse.fromAccount(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listMine(Long userId) {
        List<Account> accounts = accountRepository.findAllByUser_IdOrderByIdAsc(userId);

        return accounts
                .stream()
                .map(AccountResponse::fromAccount)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long accountId, Long userId) {
        return AccountResponse.fromAccount(getOwned(accountId, userId));
    }

    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(Pageable pageable) {
        Page<Account> page = accountRepository.findAll(pageable);
        return page.map(AccountResponse::fromAccount);
    }

    /**
     * Plain read. Returns 404 (not 403) when the account belongs to someone else.
     */
    @Transactional(readOnly = true)
    public Account getOwned(Long accountId, Long userId) {
        return accountRepository
                .findByIdAndUser_Id(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    /**
     * Locks the row (SELECT ... FOR UPDATE). Call it only inside a @Transactional method.
     */
    public Account getOwnedForUpdate(Long accountId, Long userId) {
        return accountRepository
                .findByIdAndUser_IdForUpdate(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
