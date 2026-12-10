package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.AdminMessage;
import com.monpetitatelier.entity.enums.AdminMessageDirection;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminMessageResponse {
    private UUID id;
    private AdminMessageDirection direction;
    private AdminMessageStatus status;
    private String fromEmail;
    private String fromName;
    private String toEmail;
    private String subject;
    private String body;
    private String attachmentNames;
    private String sentByName;
    private String errorMessage;
    private LocalDateTime createdAt;

    public static AdminMessageResponse from(AdminMessage m) {
        return AdminMessageResponse.builder()
                .id(m.getId())
                .direction(m.getDirection())
                .status(m.getStatus())
                .fromEmail(m.getFromEmail())
                .fromName(m.getFromName())
                .toEmail(m.getToEmail())
                .subject(m.getSubject())
                .body(m.getBody())
                .attachmentNames(m.getAttachmentNames())
                .sentByName(m.getSentByName())
                .errorMessage(m.getErrorMessage())
                .createdAt(m.getCreatedAt())
                .build();
    }
}
