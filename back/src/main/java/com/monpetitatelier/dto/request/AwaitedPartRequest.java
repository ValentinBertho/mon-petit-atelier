package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** Pièce attendue sur un OR : référence ou désignation, fournisseur, date de livraison prévue. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AwaitedPartRequest {

    @Size(max = 200)
    private String awaitedPart;

    @Size(max = 120)
    private String partSupplier;

    private LocalDate partExpectedDate;
}
