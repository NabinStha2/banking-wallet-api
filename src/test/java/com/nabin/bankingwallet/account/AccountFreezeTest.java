package com.nabin.bankingwallet.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.account.repository.AccountRepository;
import com.nabin.bankingwallet.account.service.AccountRules;
import com.nabin.bankingwallet.admin.service.AdminService;
import com.nabin.bankingwallet.audit.service.AuditService;
import com.nabin.bankingwallet.common.exception.AccountFrozenException;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

class AccountFreezeTest {

    private final AccountRepository repository = mock(AccountRepository.class);
    private final AdminService adminService = new AdminService(repository, mock(AuditService.class));
    private final AccountRules accountRules = new AccountRules(null, null);

    @Test
    void freezeBlocksMoneyMovementAndUnfreezeRestoresIt() {
        Account account = new Account();
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThat(adminService.setFrozen(1L, true, 7L, null).status()).isEqualTo("FROZEN");
        Instant frozenAt = account.getFrozenAt();
        assertThat(frozenAt).isNotNull();
        assertThat(account.getFrozenBy()).isEqualTo(7L);
        assertThatThrownBy(() -> accountRules.assertActive(account))
                .isInstanceOf(AccountFrozenException.class);

        adminService.setFrozen(1L, true, 8L, null);
        assertThat(account.getFrozenAt()).isEqualTo(frozenAt);
        assertThat(account.getFrozenBy()).isEqualTo(7L);

        assertThat(adminService.setFrozen(1L, false, 8L, null).status()).isEqualTo("ACTIVE");
        assertThat(account.getFrozenAt()).isNull();
        assertThat(account.getFrozenBy()).isNull();
        accountRules.assertActive(account);
    }

    @Test
    void frozenAccountsWithoutMetadataRemainBlockedAndCanBeUnfrozen() {
        Account account = new Account();
        account.setStatus(AccountStatus.FROZEN);
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountRules.assertActive(account))
                .isInstanceOf(AccountFrozenException.class);
        assertThat(adminService.setFrozen(1L, false, 7L, null).status()).isEqualTo("ACTIVE");
        accountRules.assertActive(account);
    }
}
