package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ContactFormRequest {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Email
    @Size(max = 150)
    private String email;

    @Size(max = 30)
    private String phone;

    @Size(max = 150)
    private String subject;

    @NotBlank
    @Size(max = 2000)
    private String message;

    /** Champ piège, invisible pour un humain (voir {@code BotCheck}). */
    private String website;

    /** Temps passé sur le formulaire, en millisecondes, mesuré par la page. */
    private String fillMs;
}
