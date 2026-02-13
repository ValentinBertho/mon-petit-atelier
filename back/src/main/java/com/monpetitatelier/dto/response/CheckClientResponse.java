package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckClientResponse {

    private boolean exists;

    private UUID clientId;

    private boolean hasUserAccount;

    private boolean hasPassword;

    private String message;
}
