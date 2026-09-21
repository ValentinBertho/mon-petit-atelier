package com.monpetitatelier.service;

import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Écriture effective d'une entrée d'audit, hors du fil de la requête et dans sa propre
 * transaction : un rollback métier ne doit jamais effacer la trace de ce qui a été tenté.
 *
 * <p>Bean séparé de {@link AuditLogService} à dessein. Le contexte de la requête (IP) et le
 * principal authentifié ne sont pas propagés au pool @Async : ils sont capturés côté appelant
 * par {@code AuditLogService}, et seule la persistance traverse ici. Tant que {@code @Async}
 * portait sur la méthode publique, {@code RequestContextHolder} renvoyait {@code null} sur le
 * fil de tâche et <b>toutes</b> les entrées partaient avec {@code ip_address} vide.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditLogWriter {

    private final AuditLogRepository auditLogRepository;

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persist(AuditLog entry) {
        try {
            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("[AUDIT] Échec d'écriture: action={} user={} error={}",
                    entry.getAction(), entry.getUserEmail(), e.getMessage());
        }
    }
}
