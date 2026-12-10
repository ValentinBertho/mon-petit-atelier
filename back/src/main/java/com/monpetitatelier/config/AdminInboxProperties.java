package com.monpetitatelier.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Messagerie de l'équipe (espace admin) : adresses d'envoi et de réception. */
@Configuration
@ConfigurationProperties(prefix = "app.admin-inbox")
@Getter
@Setter
public class AdminInboxProperties {
    /** Adresse d'expédition (domaine vérifié chez Resend). Vide : celle des e-mails automatiques. */
    private String from;
    private String fromName = "Mon Petit Atelier";
    /**
     * Domaine qui reçoit les réponses chez Resend (MX vers Resend), par ex.
     * {@code reponses.monpetitatelier.app}. Vide : les réponses partent vers l'adresse
     * d'expédition et n'arrivent pas dans la messagerie.
     */
    private String replyDomain;
    /** Secret de signature du webhook Resend « email.received » (whsec_…). */
    private String webhookSecret;
}
