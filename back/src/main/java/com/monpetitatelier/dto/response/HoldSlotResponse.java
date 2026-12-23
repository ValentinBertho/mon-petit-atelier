package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class HoldSlotResponse {
    /** Opaque token to pass to the confirm endpoint. */
    private String sessionToken;
    /** When the hold and OTP expire (UTC). */
    private Instant expiresAt;
    /** Same deadline as a duration: the phone's clock may be wrong. */
    private long expiresInSeconds;
    /** Masked email address shown to the user. */
    private String email;
}
