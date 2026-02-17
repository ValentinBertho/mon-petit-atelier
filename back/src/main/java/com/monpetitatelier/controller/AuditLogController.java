package com.monpetitatelier.controller;

import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Admin-only endpoint for querying the audit trail.
 * Accessible at GET /admin/audit-logs
 */
@RestController
@RequestMapping("/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;

    /**
     * GET /admin/audit-logs
     *
     * Query params:
     *  - page     (default 0)
     *  - size     (default 50, max 200)
     *  - userId   (optional UUID filter)
     *  - action   (optional partial match, e.g. "AUTH:LOGIN")
     *  - from     (optional ISO datetime)
     *  - to       (optional ISO datetime)
     */
    @GetMapping
    public ResponseEntity<Page<AuditLog>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {

        int cappedSize = Math.min(size, 200);
        PageRequest pageable = PageRequest.of(page, cappedSize, Sort.by("createdAt").descending());

        if (userId != null) {
            return ResponseEntity.ok(auditLogRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable));
        }
        if (action != null && !action.isBlank()) {
            return ResponseEntity.ok(
                    auditLogRepository.findByActionContainingIgnoreCaseOrderByCreatedAtDesc(action, pageable));
        }
        if (from != null && to != null) {
            return ResponseEntity.ok(
                    auditLogRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to, pageable));
        }
        return ResponseEntity.ok(auditLogRepository.findAllByOrderByCreatedAtDesc(pageable));
    }
}
