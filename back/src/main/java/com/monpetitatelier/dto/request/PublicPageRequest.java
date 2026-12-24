package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Écran « Ma page » : tout ce qu'il règle est envoyé à chaque enregistrement, un champ vide efface. */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PublicPageRequest {

    /** Absente : façade dessinée d'office. */
    @Valid
    private FacadeRequest facade;

    /** Photo affichée à la place du dessin. */
    @Size(max = 500)
    private String coverPhotoUrl;

    @Size(max = 255)
    private String logoUrl;

    @Size(max = 2000, message = "La présentation est limitée à 2 000 caractères.")
    private String description;

    @Size(max = 1000, message = "La liste des certifications est limitée à 1 000 caractères.")
    private String certifications;
}
