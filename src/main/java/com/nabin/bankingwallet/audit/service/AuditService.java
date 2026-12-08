package com.nabin.bankingwallet.audit.service;

import com.nabin.bankingwallet.audit.entity.AuditLog;
import com.nabin.bankingwallet.audit.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Transactional
    public void record(Long actorUserId, String action, String entityType, String entityId,
                       String details) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            entry.setIpAddress(attributes.getRequest().getRemoteAddr());
        }
        auditLogRepository.save(entry);
    }
}
