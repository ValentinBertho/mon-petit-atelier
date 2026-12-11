package com.monpetitatelier.service.admin;

import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.AdminFollowUpRule;
import com.monpetitatelier.entity.AdminFollowUpSend;
import com.monpetitatelier.entity.AdminMessage;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AdminEmailTemplateRepository;
import com.monpetitatelier.repository.AdminFollowUpRuleRepository;
import com.monpetitatelier.repository.AdminFollowUpSendRepository;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Relances automatiques des ateliers, coupées par défaut. Chaque règle envoie son e-mail type par
 * la messagerie, une seule fois par atelier (contrainte unique sur le journal, réservée avant
 * l'envoi). Seuls les ateliers entrés dans la situation récemment sont visés : activer une règle
 * n'écrit pas à tous les anciens ateliers d'un coup.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FollowUpAutomationService {

    static final int NEVER_CONNECTED_DAYS = 3;
    static final int ONBOARDING_DAYS = 7;
    static final int INACTIVE_DAYS = 14;
    /** Fenêtre au-delà de laquelle un atelier n'est plus relancé automatiquement. */
    static final int WINDOW_DAYS = 30;

    private final JdbcTemplate jdbc;
    private final CockpitScope scope;
    private final AdminFollowUpRuleRepository ruleRepository;
    private final AdminFollowUpSendRepository sendRepository;
    private final AdminEmailTemplateRepository templateRepository;
    private final AccountFollowUpService followUpService;
    private final AdminInboxService inboxService;
    private final AuditLogService auditLogService;

    public static String label(String ruleKey) {
        return switch (ruleKey) {
            case AdminFollowUpRule.NEVER_CONNECTED -> "Atelier ouvert, jamais connecté à " + NEVER_CONNECTED_DAYS + " jours";
            case AdminFollowUpRule.ONBOARDING_PENDING -> "Démarrage non terminé à " + ONBOARDING_DAYS + " jours";
            case AdminFollowUpRule.INACTIVE -> "Plus aucune activité depuis " + INACTIVE_DAYS + " jours";
            default -> ruleKey;
        };
    }

    private static int order(String ruleKey) {
        return switch (ruleKey) {
            case AdminFollowUpRule.NEVER_CONNECTED -> 0;
            case AdminFollowUpRule.ONBOARDING_PENDING -> 1;
            default -> 2;
        };
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> rules() {
        Map<String, Long> sentCounts = new HashMap<>();
        jdbc.query("SELECT rule_key, COUNT(*) FROM admin_follow_up_sends GROUP BY rule_key",
                rs -> { sentCounts.put(rs.getString(1), rs.getLong(2)); });
        return ruleRepository.findAll().stream()
                .sorted(Comparator.comparingInt(r -> order(r.getRuleKey())))
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("key", r.getRuleKey());
                    m.put("label", label(r.getRuleKey()));
                    m.put("enabled", r.isEnabled());
                    m.put("templateKey", r.getTemplateKey());
                    m.put("sentCount", sentCounts.getOrDefault(r.getRuleKey(), 0L));
                    m.put("updatedBy", r.getUpdatedBy());
                    m.put("updatedAt", r.getUpdatedAt());
                    return m;
                }).toList();
    }

    @Transactional
    public void updateRule(String ruleKey, Boolean enabled, String templateKey, String adminEmail) {
        AdminFollowUpRule rule = ruleRepository.findByRuleKey(ruleKey)
                .orElseThrow(() -> new ResourceNotFoundException("AdminFollowUpRule", "key", ruleKey));
        if (templateKey != null) {
            if (templateRepository.findByTemplateKey(templateKey).isEmpty()) {
                throw new BadRequestException("Modèle d'e-mail inconnu");
            }
            rule.setTemplateKey(templateKey);
        }
        if (enabled != null) rule.setEnabled(enabled);
        rule.setUpdatedBy(adminEmail);
        ruleRepository.save(rule);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> journal() {
        Map<UUID, String> names = scope.garageNames();
        return sendRepository.findTop50ByOrderByCreatedAtDesc().stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ruleKey", s.getRuleKey());
            m.put("ruleLabel", label(s.getRuleKey()));
            m.put("garageId", s.getGarageId());
            m.put("garageName", names.get(s.getGarageId()));
            m.put("conversationId", s.getConversationId());
            m.put("sent", s.isSent());
            m.put("createdAt", s.getCreatedAt());
            return m;
        }).toList();
    }

    /** Passage quotidien : envoie ce que les règles actives demandent. Renvoie le nombre d'e-mails partis. */
    public int run() {
        int sent = 0;
        for (AdminFollowUpRule rule : ruleRepository.findAll()) {
            if (!rule.isEnabled()) continue;
            List<UUID> candidates;
            try {
                candidates = candidates(rule.getRuleKey(), LocalDateTime.now());
            } catch (Exception e) {
                log.warn("[RELANCE] Règle {} non évaluée : {}", rule.getRuleKey(), e.getMessage());
                continue;
            }
            for (UUID garageId : candidates) {
                if (send(rule, garageId)) sent++;
            }
        }
        if (sent > 0) log.info("[RELANCE] {} relance(s) automatique(s) envoyée(s)", sent);
        return sent;
    }

    private boolean send(AdminFollowUpRule rule, UUID garageId) {
        if (sendRepository.existsByRuleKeyAndGarageId(rule.getRuleKey(), garageId)) return false;
        AdminFollowUpSend entry;
        try {
            // Réservé avant l'envoi : un second serveur, ou un nouveau passage, ne renvoie pas.
            entry = sendRepository.saveAndFlush(AdminFollowUpSend.builder()
                    .ruleKey(rule.getRuleKey()).garageId(garageId).sent(false).build());
        } catch (DataIntegrityViolationException e) {
            return false;
        }
        try {
            AdminConversation conversation = followUpService.sendTemplate(garageId, rule.getTemplateKey(), null, null, null);
            List<AdminMessage> messages = inboxService.messages(conversation.getId());
            boolean ok = !messages.isEmpty() && messages.get(messages.size() - 1).getStatus() == AdminMessageStatus.SENT;
            entry.setConversationId(conversation.getId());
            entry.setSent(ok);
            sendRepository.save(entry);
            auditLogService.log(null, null, "relance-automatique", "ADMIN:AUTO_FOLLOW_UP_SENT", "Garage",
                    garageId.toString(), rule.getRuleKey());
            return ok;
        } catch (Exception e) {
            log.warn("[RELANCE] Règle {} : envoi impossible pour l'atelier {} : {}", rule.getRuleKey(), garageId, e.getMessage());
            return false;
        }
    }

    /** Ateliers à relancer pour une règle, ateliers d'essai et de démonstration exclus. */
    List<UUID> candidates(String ruleKey, LocalDateTime now) {
        Set<UUID> excluded = scope.excludedGarageIds();
        List<UUID> ids = switch (ruleKey) {
            case AdminFollowUpRule.NEVER_CONNECTED -> jdbc.queryForList("""
                    SELECT g.id FROM garages g
                    WHERE g.active = TRUE AND g.demo = FALSE AND g.created_at < ? AND g.created_at >= ?
                      AND NOT EXISTS (SELECT 1 FROM staff_activity_days s WHERE s.garage_id = g.id)
                      AND NOT EXISTS (SELECT 1 FROM audit_logs a JOIN users u ON u.id = a.user_id
                                      WHERE u.garage_id = g.id AND a.action = 'AUTH:LOGIN_SUCCESS')
                    """, UUID.class,
                    Timestamp.valueOf(now.minusDays(NEVER_CONNECTED_DAYS)), Timestamp.valueOf(now.minusDays(WINDOW_DAYS)));
            case AdminFollowUpRule.ONBOARDING_PENDING -> jdbc.queryForList("""
                    SELECT id FROM garages
                    WHERE active = TRUE AND demo = FALSE AND onboarding_completed = FALSE
                      AND created_at < ? AND created_at >= ?
                    """, UUID.class,
                    Timestamp.valueOf(now.minusDays(ONBOARDING_DAYS)), Timestamp.valueOf(now.minusDays(WINDOW_DAYS)));
            case AdminFollowUpRule.INACTIVE -> inactive(now.toLocalDate());
            default -> List.of();
        };
        return ids.stream().filter(id -> !excluded.contains(id)).toList();
    }

    /** Dernière activité il y a 14 à 44 jours (suivi quotidien ou connexion). */
    private List<UUID> inactive(LocalDate today) {
        Map<UUID, LocalDate> last = new HashMap<>();
        LocalDate since = today.minusDays(INACTIVE_DAYS + WINDOW_DAYS);
        jdbc.query("SELECT garage_id, MAX(activity_day) FROM staff_activity_days GROUP BY garage_id",
                rs -> { last.merge(rs.getObject(1, UUID.class), rs.getDate(2).toLocalDate(), FollowUpAutomationService::max); });
        jdbc.query("""
                SELECT u.garage_id, MAX(a.created_at) FROM audit_logs a JOIN users u ON u.id = a.user_id
                WHERE a.action = 'AUTH:LOGIN_SUCCESS' AND u.garage_id IS NOT NULL
                  AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                GROUP BY u.garage_id
                """,
                rs -> { last.merge(rs.getObject(1, UUID.class), rs.getTimestamp(2).toLocalDateTime().toLocalDate(), FollowUpAutomationService::max); });
        Set<UUID> active = new HashSet<>(jdbc.queryForList(
                "SELECT id FROM garages WHERE active = TRUE AND demo = FALSE", UUID.class));
        LocalDate limit = today.minusDays(INACTIVE_DAYS);
        List<UUID> out = new ArrayList<>();
        last.forEach((garageId, day) -> {
            if (garageId != null && active.contains(garageId) && !day.isAfter(limit) && day.isAfter(since)) out.add(garageId);
        });
        return out;
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
