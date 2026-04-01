package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.EmailQueueStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmailQueueResponse {
    private UUID id;
    private String recipient;
    private String subject;
    private EmailQueueStatus status;
    private int attempts;
    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
    private String errorMessage;
}
