package com.monpetitatelier.service;

import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.UserFeedback;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserFeedbackRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.util.RouteTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Retours envoyés depuis l'application par le bouton « Signaler un bug / Poser une question ».
 * Chaque retour est gardé (statut nouveau, en cours, traité) et signalé par e-mail à l'équipe
 * (ADMIN_NOTIFICATION_EMAIL). La réponse part par la messagerie de l'admin.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {

    public static final Map<String, String> TYPES = Map.of(
            "bug", "Bug", "question", "Question", "feature", "Suggestion", "other", "Autre");
    static final Set<String> STATUSES = Set.of(UserFeedback.NEW, UserFeedback.IN_PROGRESS, UserFeedback.DONE);
    static final int MAX_MESSAGE = 5000;

    private final UserFeedbackRepository feedbackRepository;
    private final UserRepository userRepository;
    private final GarageRepository garageRepository;
    private final EmailService emailService;
    private final AdminInboxService inboxService;
    private final com.monpetitatelier.config.AppProperties appProperties;

    @Value("${app.admin.notification-email:}")
    private String adminNotificationEmail;

    @Transactional
    public UserFeedback submit(User sender, String type, String subject, String message, String page) {
        // Relu dans la transaction : l'atelier du compte (chargé à la demande) sert à l'alerte.
        User user = sender.getId() == null ? sender : userRepository.findById(sender.getId()).orElse(sender);
        String cleanType = type != null && TYPES.containsKey(type) ? type : "other";
        String cleanSubject = subject == null ? "" : subject.strip();
        String cleanMessage = message == null ? "" : message.strip();
        if (cleanSubject.isEmpty() || cleanMessage.isEmpty()) {
            throw new BadRequestException("Sujet et message sont obligatoires.");
        }
        if (cleanSubject.length() > 200) throw new BadRequestException("Sujet trop long (200 caractères au plus).");
        if (cleanMessage.length() > MAX_MESSAGE) throw new BadRequestException("Message trop long (5 000 caractères au plus).");

        UserFeedback feedback = feedbackRepository.save(UserFeedback.builder()
                .type(cleanType)
                .subject(cleanSubject)
                .message(cleanMessage)
                .route(page == null || page.isBlank() ? null : RouteTemplate.fromPath(page))
                .userId(user.getId())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .build());
        notifyTeam(feedback, user);
        return feedback;
    }

    private void notifyTeam(UserFeedback feedback, User user) {
        if (adminNotificationEmail == null || adminNotificationEmail.isBlank()) return;
        try {
            String who = EmailService.esc(((Objects.toString(user.getFirstName(), "") + " "
                    + Objects.toString(user.getLastName(), "")).strip()));
            String garage = user.getGarage() != null ? " · " + EmailService.esc(user.getGarage().getName()) : "";
            String html = "<p><b>" + EmailService.esc(TYPES.get(feedback.getType())) + "</b> de " + who + garage + "</p>"
                    + "<p><b>" + EmailService.esc(feedback.getSubject()) + "</b></p>"
                    + "<p>" + EmailService.esc(feedback.getMessage()).replace("\n", "<br>") + "</p>"
                    + (feedback.getRoute() != null ? "<p style=\"color:#6B7280\">Page : " + EmailService.esc(feedback.getRoute()) + "</p>" : "")
                    + "<p><a href=\"" + appProperties.getUrl() + "/admin/retours\">Voir et répondre depuis l'admin</a></p>";
            emailService.sendEmail(adminNotificationEmail,
                    "[Retour][" + TYPES.get(feedback.getType()) + "] " + feedback.getSubject(), html);
        } catch (RuntimeException e) {
            log.warn("[FEEDBACK] Alerte non envoyée à {} : {}", LogMask.email(adminNotificationEmail), e.getMessage());
        }
    }

    // ── Admin ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String status) {
        List<UserFeedback> rows = status == null || status.isBlank() || "all".equals(status)
                ? feedbackRepository.findTop200ByOrderByCreatedAtDesc()
                : feedbackRepository.findTop200ByStatusOrderByCreatedAtDesc(status);
        Map<UUID, User> users = new HashMap<>();
        userRepository.findAllById(rows.stream().map(UserFeedback::getUserId).filter(Objects::nonNull).distinct().toList())
                .forEach(u -> users.put(u.getId(), u));
        Map<UUID, String> garages = new HashMap<>();
        garageRepository.findAllById(rows.stream().map(UserFeedback::getGarageId).filter(Objects::nonNull).distinct().toList())
                .forEach(g -> garages.put(g.getId(), g.getName()));
        return rows.stream().map(f -> toMap(f, users.get(f.getUserId()), garages.get(f.getGarageId()))).toList();
    }

    @Transactional
    public Map<String, Object> setStatus(UUID id, String status) {
        if (!STATUSES.contains(status)) throw new BadRequestException("Statut inconnu.");
        UserFeedback feedback = get(id);
        feedback.setStatus(status);
        feedback.setHandledAt(UserFeedback.DONE.equals(status) ? LocalDateTime.now() : null);
        return toMap(feedbackRepository.save(feedback), null, null);
    }

    /** Répond par la messagerie, au compte qui a envoyé le retour (adresse relue depuis le compte). */
    public AdminConversation reply(UUID id, String body, User author) {
        UserFeedback feedback = get(id);
        if (feedback.getUserId() == null || userRepository.findById(feedback.getUserId()).isEmpty()) {
            throw new BadRequestException("Le compte qui a envoyé ce retour n'existe plus.");
        }
        AdminConversation conversation = inboxService.start(AdminInboxService.NewConversation.builder()
                .userId(feedback.getUserId())
                .subject("Re: " + feedback.getSubject())
                .body(body)
                .build(), author);
        markReplied(id, conversation.getId());
        return conversation;
    }

    @Transactional
    void markReplied(UUID id, UUID conversationId) {
        UserFeedback feedback = get(id);
        feedback.setConversationId(conversationId);
        if (UserFeedback.NEW.equals(feedback.getStatus())) feedback.setStatus(UserFeedback.IN_PROGRESS);
        feedbackRepository.save(feedback);
    }

    private UserFeedback get(UUID id) {
        return feedbackRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("UserFeedback", "id", id));
    }

    private Map<String, Object> toMap(UserFeedback f, User user, String garageName) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.getId());
        m.put("type", f.getType());
        m.put("typeLabel", TYPES.getOrDefault(f.getType(), "Autre"));
        m.put("subject", f.getSubject());
        m.put("message", f.getMessage());
        m.put("route", f.getRoute());
        m.put("status", f.getStatus());
        m.put("createdAt", f.getCreatedAt());
        m.put("handledAt", f.getHandledAt());
        m.put("conversationId", f.getConversationId());
        m.put("userId", f.getUserId());
        m.put("garageId", f.getGarageId());
        if (user != null) {
            m.put("userName", ((Objects.toString(user.getFirstName(), "") + " " + Objects.toString(user.getLastName(), "")).strip()));
            m.put("userRole", user.getRole() != null ? user.getRole().name() : null);
        }
        m.put("garageName", garageName);
        return m;
    }
}
