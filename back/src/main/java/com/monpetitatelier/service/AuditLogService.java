package com.monpetitatelier.service;

import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/**
 * Point d'entrée unique pour écrire dans le journal d'audit.
 *
 * <p>Les méthodes publiques sont <b>synchrones</b> : elles s'exécutent sur le fil de la requête,
 * où l'IP et l'utilisateur authentifié sont encore lisibles. Seule la persistance est renvoyée
 * à {@link AuditLogWriter} (asynchrone, transaction dédiée).
 *
 * <p>Ce que l'on écrit ici est lu par un administrateur plateforme : on journalise des
 * identifiants et des montants, jamais le contenu des champs personnels (nom, e-mail client,
 * plaque, adresse). {@code audit_logs} n'est pas chiffré au repos et survit à l'anonymisation
 * RGPD du client concerné.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogService {

    /** Longueur de la colonne {@code detail} (migration 010). */
    private static final int DETAIL_MAX_LENGTH = 2000;

    private final AuditLogWriter auditLogWriter;

    /**
     * Journalise une action au nom de l'utilisateur authentifié courant.
     * À utiliser depuis un service ou un contrôleur appelé dans le contexte d'une requête.
     */
    public void logCurrentUser(String action, String entityType, String entityId, String detail) {
        logCurrentUser(null, action, entityType, entityId, detail);
    }

    /**
     * Journalise une action d'atelier au nom de l'utilisateur authentifié courant. L'entrée est
     * rattachée à {@code garageId}, ce qui la rend visible du gérant de cet atelier.
     */
    public void logCurrentUser(UUID garageId, String action, String entityType, String entityId, String detail) {
        UserPrincipal principal = resolvePrincipal();
        if (principal == null) {
            log(garageId, null, null, action, entityType, entityId, detail);
            return;
        }
        String enrichedDetail = principal.isImpersonated()
                ? append(detail, "via l'admin " + principal.getImpersonatedBy())
                : detail;
        log(garageId, principal.getId(), principal.getEmail(), action, entityType, entityId, enrichedDetail);
    }

    /**
     * Journalise une action au nom d'un utilisateur explicitement désigné.
     */
    public void log(UUID userId, String userEmail, String action,
                    String entityType, String entityId, String detail) {
        log(null, userId, userEmail, action, entityType, entityId, detail);
    }

    /**
     * Journalise une action d'atelier au nom d'un utilisateur explicitement désigné.
     */
    public void log(UUID garageId, UUID userId, String userEmail, String action,
                    String entityType, String entityId, String detail) {
        auditLogWriter.persist(AuditLog.builder()
                .garageId(garageId)
                .userId(userId)
                .userEmail(userEmail)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .detail(truncate(detail))
                .ipAddress(resolveIp())
                .build());
    }

    /**
     * Journalise une action sans acteur identifié (échec de connexion, route publique).
     */
    public void logAnonymous(String action, String entityType, String entityId, String detail) {
        log(null, null, action, entityType, entityId, detail);
    }

    /**
     * Identifiant de l'utilisateur authentifié courant, {@code null} hors requête (tâche
     * planifiée) ou sur une route publique.
     */
    public UUID currentUserId() {
        UserPrincipal principal = resolvePrincipal();
        return principal != null ? principal.getId() : null;
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            return null;
        }
        return principal;
    }

    private static String append(String detail, String suffix) {
        return (detail == null || detail.isBlank()) ? suffix : detail + " — " + suffix;
    }

    private static String truncate(String detail) {
        if (detail == null || detail.length() <= DETAIL_MAX_LENGTH) {
            return detail;
        }
        return detail.substring(0, DETAIL_MAX_LENGTH - 1) + "…";
    }

    private String resolveIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest req = attrs.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String first = forwarded.split(",")[0].trim();
                return first.length() <= 45 ? first : first.substring(0, 45);
            }
            return req.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
