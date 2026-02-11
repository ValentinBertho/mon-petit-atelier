package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.MessageSender;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentMessageResponse {
    private UUID id;
    private UUID appointmentId;
    private String message;
    private MessageSender sender;
    private String senderName;  // Name of the user who sent the message
    private LocalDateTime createdAt;
    private Boolean readByClient;
    private Boolean readByGarage;
}
