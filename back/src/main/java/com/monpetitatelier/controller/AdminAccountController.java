package com.monpetitatelier.controller;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.FeedbackService;
import com.monpetitatelier.service.admin.AccountFollowUpService;
import com.monpetitatelier.service.admin.AccountHealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Suivi des ateliers par l'équipe (lot 2 du hub admin) : score de santé, frise, notes,
 * étiquettes, rappels, e-mails types, retours des utilisateurs. Une route par bloc : chaque bloc
 * de la fiche se charge et échoue seul. Les gestes de l'équipe sont journalisés sans atelier
 * (garage_id vide) : le journal d'activité de l'atelier ne les montre pas.
 */
@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AccountHealthService healthService;
    private final AccountFollowUpService followUpService;
    private final FeedbackService feedbackService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final AdminInboxService inboxService;

    // ── Score et frise ─────────────────────────────────────────────────────────

    @GetMapping("/accounts/scores")
    public List<AccountHealthService.Score> scores() {
        return healthService.scores();
    }

    @GetMapping("/accounts/tags")
    public Map<UUID, List<Map<String, Object>>> tagsByGarage() {
        Map<UUID, List<Map<String, Object>>> out = new HashMap<>();
        followUpService.tagsByGarage().forEach((g, tags) -> out.put(g, tags.stream().map(this::tag).toList()));
        return out;
    }

    @GetMapping("/accounts/{garageId}/score")
    public AccountHealthService.Score score(@PathVariable UUID garageId) {
        return healthService.score(garageId);
    }

    @GetMapping("/accounts/{garageId}/timeline")
    public AccountHealthService.Timeline timeline(@PathVariable UUID garageId) {
        return healthService.timeline(garageId);
    }

    // ── Notes ──────────────────────────────────────────────────────────────────

    @GetMapping("/accounts/{garageId}/notes")
    public List<Map<String, Object>> notes(@PathVariable UUID garageId) {
        return followUpService.notes(garageId).stream().map(this::note).toList();
    }

    @PostMapping("/accounts/{garageId}/notes")
    public ResponseEntity<Map<String, Object>> addNote(@PathVariable UUID garageId, @RequestBody Map<String, String> body,
                                                       @AuthenticationPrincipal UserDetails principal) {
        AdminGarageNote note = followUpService.addNote(garageId, body.get("body"), author(principal));
        auditLogService.logCurrentUser("ADMIN:ACCOUNT_NOTE_ADDED", "Garage", garageId.toString(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(note(note));
    }

    @DeleteMapping("/accounts/{garageId}/notes/{noteId}")
    public ResponseEntity<Void> deleteNote(@PathVariable UUID garageId, @PathVariable UUID noteId) {
        followUpService.deleteNote(garageId, noteId);
        auditLogService.logCurrentUser("ADMIN:ACCOUNT_NOTE_DELETED", "Garage", garageId.toString(), null);
        return ResponseEntity.noContent().build();
    }

    // ── Étiquettes ─────────────────────────────────────────────────────────────

    @GetMapping("/tags")
    public List<Map<String, Object>> tags() {
        return followUpService.tags().stream().map(this::tagWithCount).toList();
    }

    @PostMapping("/tags")
    public ResponseEntity<Map<String, Object>> createTag(@RequestBody Map<String, String> body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tagWithCount(followUpService.createTag(body.get("name"), body.get("color"))));
    }

    @PutMapping("/tags/{tagId}")
    public Map<String, Object> updateTag(@PathVariable UUID tagId, @RequestBody Map<String, String> body) {
        return tagWithCount(followUpService.updateTag(tagId, body.get("name"), body.get("color")));
    }

    @DeleteMapping("/tags/{tagId}")
    public ResponseEntity<Void> deleteTag(@PathVariable UUID tagId) {
        followUpService.deleteTag(tagId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/accounts/{garageId}/tags")
    public List<Map<String, Object>> garageTags(@PathVariable UUID garageId) {
        return followUpService.tagsOf(garageId).stream().map(this::tag).toList();
    }

    @PostMapping("/accounts/{garageId}/tags")
    public List<Map<String, Object>> addTag(@PathVariable UUID garageId, @RequestBody Map<String, String> body) {
        UUID tagId = body.get("tagId") == null || body.get("tagId").isBlank() ? null : UUID.fromString(body.get("tagId"));
        return followUpService.addTag(garageId, tagId, body.get("name")).stream().map(this::tag).toList();
    }

    @DeleteMapping("/accounts/{garageId}/tags/{tagId}")
    public List<Map<String, Object>> removeTag(@PathVariable UUID garageId, @PathVariable UUID tagId) {
        return followUpService.removeTag(garageId, tagId).stream().map(this::tag).toList();
    }

    // ── Rappels ────────────────────────────────────────────────────────────────

    @GetMapping("/accounts/{garageId}/reminders")
    public List<Map<String, Object>> reminders(@PathVariable UUID garageId) {
        return followUpService.reminders(garageId).stream().map(this::reminder).toList();
    }

    @PostMapping("/accounts/{garageId}/reminders")
    public ResponseEntity<Map<String, Object>> addReminder(@PathVariable UUID garageId, @RequestBody Map<String, String> body,
                                                           @AuthenticationPrincipal UserDetails principal) {
        LocalDate due;
        try {
            due = body.get("dueDate") == null ? null : LocalDate.parse(body.get("dueDate"));
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Date du rappel illisible.");
        }
        AdminGarageReminder r = followUpService.addReminder(garageId, due, body.get("text"), author(principal));
        auditLogService.logCurrentUser("ADMIN:ACCOUNT_REMINDER_ADDED", "Garage", garageId.toString(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(reminder(r));
    }

    @PatchMapping("/accounts/{garageId}/reminders/{reminderId}")
    public Map<String, Object> updateReminder(@PathVariable UUID garageId, @PathVariable UUID reminderId,
                                              @RequestBody Map<String, Object> body) {
        return reminder(followUpService.setReminderDone(garageId, reminderId, Boolean.TRUE.equals(body.get("done"))));
    }

    @DeleteMapping("/accounts/{garageId}/reminders/{reminderId}")
    public ResponseEntity<Void> deleteReminder(@PathVariable UUID garageId, @PathVariable UUID reminderId) {
        followUpService.deleteReminder(garageId, reminderId);
        return ResponseEntity.noContent().build();
    }

    // ── E-mails types ──────────────────────────────────────────────────────────

    @GetMapping("/email-templates")
    public List<Map<String, Object>> templates() {
        return followUpService.templates().stream().map(this::template).toList();
    }

    @PutMapping("/email-templates/{id}")
    public Map<String, Object> updateTemplate(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        AdminEmailTemplate t = followUpService.updateTemplate(id, body.get("name"), body.get("subject"), body.get("body"));
        auditLogService.logCurrentUser("ADMIN:EMAIL_TEMPLATE_UPDATED", "AdminEmailTemplate", id.toString(), t.getTemplateKey());
        return template(t);
    }

    @GetMapping("/accounts/{garageId}/templates/{key}")
    public AccountFollowUpService.Draft preview(@PathVariable UUID garageId, @PathVariable String key) {
        return followUpService.preview(garageId, key);
    }

    /** Le corps ne porte que l'objet et le texte : aucune adresse n'est lue du formulaire. */
    @PostMapping("/accounts/{garageId}/templates/{key}/send")
    public ResponseEntity<Map<String, Object>> sendTemplate(@PathVariable UUID garageId, @PathVariable String key,
                                                            @RequestBody Map<String, String> body,
                                                            @AuthenticationPrincipal UserDetails principal) {
        AdminConversation conversation = followUpService.sendTemplate(garageId, key, body.get("subject"), body.get("body"),
                author(principal));
        auditLogService.logCurrentUser("ADMIN:ACCOUNT_TEMPLATE_SENT", "Garage", garageId.toString(), key);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("conversationId", conversation.getId());
        out.put("to", conversation.getContactEmail());
        List<AdminMessage> messages = inboxService.messages(conversation.getId());
        out.put("sent", !messages.isEmpty() && messages.get(messages.size() - 1).getStatus() == AdminMessageStatus.SENT);
        return ResponseEntity.status(HttpStatus.CREATED).body(out);
    }

    // ── Retours des utilisateurs ───────────────────────────────────────────────

    @GetMapping("/feedback")
    public List<Map<String, Object>> feedback(@RequestParam(defaultValue = "all") String status) {
        return feedbackService.list(status);
    }

    @PatchMapping("/feedback/{id}")
    public Map<String, Object> setFeedbackStatus(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        Map<String, Object> out = feedbackService.setStatus(id, body.get("status"));
        auditLogService.logCurrentUser("ADMIN:FEEDBACK_STATUS", "UserFeedback", id.toString(), body.get("status"));
        return out;
    }

    @PostMapping("/feedback/{id}/reply")
    public ResponseEntity<Map<String, Object>> replyFeedback(@PathVariable UUID id, @RequestBody Map<String, String> body,
                                                             @AuthenticationPrincipal UserDetails principal) {
        AdminConversation conversation = feedbackService.reply(id, body.get("body"), author(principal));
        auditLogService.logCurrentUser("ADMIN:FEEDBACK_REPLIED", "UserFeedback", id.toString(), null);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("conversationId", conversation.getId()));
    }

    // ── Outils ─────────────────────────────────────────────────────────────────

    private User author(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", principal.getUsername()));
    }

    private Map<String, Object> note(AdminGarageNote n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("body", n.getBody());
        m.put("authorName", n.getAuthorName());
        m.put("createdAt", n.getCreatedAt());
        return m;
    }

    private Map<String, Object> tag(AdminTag t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("name", t.getName());
        m.put("color", t.getColor());
        return m;
    }

    private Map<String, Object> tagWithCount(AdminTag t) {
        Map<String, Object> m = tag(t);
        m.put("garageCount", t.getGarageIds().size());
        return m;
    }

    private Map<String, Object> reminder(AdminGarageReminder r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("dueDate", r.getDueDate());
        m.put("text", r.getText());
        m.put("doneAt", r.getDoneAt());
        m.put("createdBy", r.getCreatedBy());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private Map<String, Object> template(AdminEmailTemplate t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("key", t.getTemplateKey());
        m.put("name", t.getName());
        m.put("subject", t.getSubject());
        m.put("body", t.getBody());
        return m;
    }
}
