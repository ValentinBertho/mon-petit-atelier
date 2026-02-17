package com.monpetitatelier.service;

import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/**
 * Central service for writing audit log entries.
 * All writes are async and use a separate transaction so that
 * a business rollback never discards the audit trail.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    /**
     * Log an action performed by an authenticated user.
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(UUID userId, String userEmail, String action,
                    String entityType, String entityId, String detail) {
        try {
            AuditLog entry = AuditLog.builder()
                    .userId(userId)
                    .userEmail(userEmail)
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .detail(detail)
                    .ipAddress(resolveIp())
                    .build();
            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("[AUDIT] Failed to persist audit log entry: action={} user={} error={}",
                    action, userEmail, e.getMessage());
        }
    }

    /**
     * Log an action performed by an anonymous actor (e.g. failed login).
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logAnonymous(String action, String entityType, String entityId, String detail) {
        log(null, null, action, entityType, entityId, detail);
    }

    private String resolveIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest req = attrs.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
