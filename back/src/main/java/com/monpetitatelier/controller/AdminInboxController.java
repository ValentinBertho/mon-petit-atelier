package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AdminConversationRequest;
import com.monpetitatelier.dto.request.AdminMessageRequest;
import com.monpetitatelier.dto.response.AdminConversationResponse;
import com.monpetitatelier.dto.response.AdminMessageResponse;
import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.AuditLogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Messagerie de l'équipe Mon Petit Atelier (espace admin). */
@RestController
@RequestMapping("/admin/inbox")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminInboxController {

    private final AdminInboxService inboxService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "from", inboxService.fromAddress(),
                "receivingEnabled", inboxService.receivingEnabled(),
                "unread", inboxService.unreadCount());
    }

    @GetMapping("/conversations")
    public List<AdminConversationResponse> list(@RequestParam(defaultValue = "inbox") String filter,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(required = false) String email,
                                                @RequestParam(required = false) UUID workshopRequestId,
                                                @RequestParam(required = false) UUID garageId) {
        List<AdminConversation> conversations = (email != null || workshopRequestId != null || garageId != null)
                ? inboxService.findForContact(email, workshopRequestId, garageId)
                : inboxService.list(filter, q);
        return conversations.stream().map(AdminConversationResponse::from).toList();
    }

    @GetMapping("/conversations/{id}")
    public AdminConversationResponse get(@PathVariable UUID id) {
        return withMessages(inboxService.open(id));
    }

    @PostMapping("/conversations")
    public ResponseEntity<AdminConversationResponse> start(@Valid @RequestBody AdminConversationRequest request,
                                                           @AuthenticationPrincipal UserDetails principal) {
        AdminConversation conversation = inboxService.start(AdminInboxService.NewConversation.builder()
                .contactType(request.getContactType())
                .email(request.getEmail())
                .name(request.getName())
                .workshopRequestId(request.getWorkshopRequestId())
                .garageId(request.getGarageId())
                .userId(request.getUserId())
                .subject(request.getSubject())
                .body(request.getBody())
                .build(), author(principal));
        auditLogService.logCurrentUser("ADMIN:INBOX_CONVERSATION_STARTED", "ADMIN_CONVERSATION",
                conversation.getId().toString(), conversation.getContactType().label());
        return ResponseEntity.status(HttpStatus.CREATED).body(withMessages(conversation));
    }

    @PostMapping("/conversations/{id}/messages")
    public ResponseEntity<AdminMessageResponse> reply(@PathVariable UUID id,
                                                      @Valid @RequestBody AdminMessageRequest request,
                                                      @AuthenticationPrincipal UserDetails principal) {
        var message = inboxService.reply(id, request.getBody(), author(principal));
        auditLogService.logCurrentUser("ADMIN:INBOX_MESSAGE_SENT", "ADMIN_CONVERSATION", id.toString(),
                message.getStatus().name());
        return ResponseEntity.status(HttpStatus.CREATED).body(AdminMessageResponse.from(message));
    }

    @PatchMapping("/conversations/{id}")
    public AdminConversationResponse update(@PathVariable UUID id, @RequestBody Map<String, Object> changes) {
        AdminConversation conversation = null;
        if (changes.get("archived") instanceof Boolean archived) {
            conversation = inboxService.setArchived(id, archived);
        }
        if (Boolean.TRUE.equals(changes.get("unread"))) {
            conversation = inboxService.markUnread(id);
        }
        return AdminConversationResponse.from(conversation != null ? conversation : inboxService.open(id));
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        inboxService.delete(id);
        auditLogService.logCurrentUser("ADMIN:INBOX_CONVERSATION_DELETED", "ADMIN_CONVERSATION", id.toString(), null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/contacts")
    public List<AdminInboxService.ContactSuggestion> contacts(@RequestParam(defaultValue = "") String q) {
        return inboxService.searchContacts(q);
    }

    private AdminConversationResponse withMessages(AdminConversation conversation) {
        AdminConversationResponse response = AdminConversationResponse.from(conversation);
        response.setReplyAddress(inboxService.replyAddress(conversation));
        response.setMessages(inboxService.messages(conversation.getId()).stream().map(AdminMessageResponse::from).toList());
        return response;
    }

    private User author(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", principal.getUsername()));
    }
}
