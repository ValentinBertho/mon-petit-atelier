package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Atelier d'essai demandé depuis la landing : {@code CYCLE} pour un atelier vélo, sinon garage auto. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DemoSandboxRequest {

    private String garageType;

    public boolean isBike() {
        return "CYCLE".equalsIgnoreCase(garageType);
    }
}
