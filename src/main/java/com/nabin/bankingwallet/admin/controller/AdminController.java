package com.nabin.bankingwallet.admin.controller;

import com.nabin.bankingwallet.account.dto.response.AccountResponse;
import com.nabin.bankingwallet.account.service.AccountService;
import com.nabin.bankingwallet.admin.dto.FreezeRequest;
import com.nabin.bankingwallet.admin.service.AdminService;
import com.nabin.bankingwallet.audit.entity.AuditLog;
import com.nabin.bankingwallet.audit.repository.AuditLogRepository;
import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.transaction.dto.TransactionFilter;
import com.nabin.bankingwallet.transaction.dto.response.PageResponse;
import com.nabin.bankingwallet.transaction.dto.response.TransactionResponse;
import com.nabin.bankingwallet.transaction.service.TransactionQueryService;
import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;
    private final AccountService accountService;
    private final AuditLogRepository auditLogRepository;
    private final TransactionQueryService queryService;

    @PostMapping("/accounts/{id}/freeze")
    public AccountResponse freeze(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) FreezeRequest body) {
        return adminService.setFrozen(id, true, admin.getId(), body == null ? null : body.reason());
    }

    @PostMapping("/accounts/{id}/unfreeze")
    public AccountResponse unfreeze(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) FreezeRequest body) {
        return adminService.setFrozen(id, false, admin.getId(), body == null ? null : body.reason());
    }

    @GetMapping("/accounts")
    public ResponseEntity<Page<AccountResponse>> accounts(Pageable pageable) {
        return ResponseEntity.ok(accountService.getAllAccounts(newestFirst(pageable)));
    }

    @GetMapping("/transactions")
    public ResponseEntity<PageResponse<TransactionResponse>> transactions(
            @RequestParam(required = false) Long accountId,
            TransactionFilter filter,
            Pageable pageable) {
        return ResponseEntity.ok(queryService.searchAll(accountId, filter, pageable));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<Page<AuditLogDto>> auditLogs(
            @RequestParam(required = false) String action,
            Pageable pageable) {
        Pageable safe = newestFirst(pageable);
        Page<AuditLog> page = (action == null || action.isBlank())
                ? auditLogRepository.findAll(safe)
                : auditLogRepository.findByAction(action, safe);
        return ResponseEntity.ok(page.map(AuditLogDto::fromAuditLog));
    }

    private Pageable newestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "id"));
    }

    public record AuditLogDto(
            Long id,
            Long actorUserId,
            String action,
            String entityType,
            String entityId,
            String details,
            String ipAddress,
            Instant createdAt
    ) {
        public static AuditLogDto fromAuditLog(AuditLog auditLog) {
            return new AuditLogDto(
                    auditLog.getId(),
                    auditLog.getActorUserId(),
                    auditLog.getAction(),
                    auditLog.getEntityType(),
                    auditLog.getEntityId(),
                    auditLog.getDetails(),
                    auditLog.getIpAddress(),
                    auditLog.getCreatedAt()
            );
        }
    }
}
