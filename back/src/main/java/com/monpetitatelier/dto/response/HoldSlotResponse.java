package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class HoldSlotResponse {
    /** Opaque token to pass to the confirm endpoint. */
    private String sessionToken;
    /** When the hold and OTP expire. */
    private LocalDateTime expiresAt;
    /** Masked email address shown to the user. */
    private String email;
}
