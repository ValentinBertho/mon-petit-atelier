package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.enums.AdminContactType;
import com.monpetitatelier.entity.enums.AdminMessageDirection;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class AdminConversationResponse {
    private UUID id;
    private String subject;
    private String contactEmail;
    private String contactName;
    private AdminContactType contactType;
    private UUID workshopRequestId;
    private UUID garageId;
    private UUID userId;
    private boolean archived;
    private int unreadCount;
    private LocalDateTime lastMessageAt;
    private String lastMessagePreview;
    private AdminMessageDirection lastMessageDirection;
    private LocalDateTime createdAt;
    /** Adresse à laquelle le contact répond (propre à la conversation quand la réception est active). */
    private String replyAddress;
    /** Présent seulement à l'ouverture d'une conversation. */
    private List<AdminMessageResponse> messages;

    public static AdminConversationResponse from(AdminConversation c) {
        return AdminConversationResponse.builder()
                .id(c.getId())
                .subject(c.getSubject())
                .contactEmail(c.getContactEmail())
                .contactName(c.getContactName())
                .contactType(c.getContactType())
                .workshopRequestId(c.getWorkshopRequestId())
                .garageId(c.getGarageId())
                .userId(c.getUserId())
                .archived(c.isArchived())
                .unreadCount(c.getUnreadCount())
                .lastMessageAt(c.getLastMessageAt())
                .lastMessagePreview(c.getLastMessagePreview())
                .lastMessageDirection(c.getLastMessageDirection())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
