package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String token;

    private String refreshToken;

    /** Identifiant du compte : le planning d'un mécanicien filtre ses RDV et OR par cet id. */
    private UUID userId;

    private String email;

    private String firstName;

    private String lastName;

    private String role;

    private UUID garageId;

    private UUID clientId;

    /** Atelier d'essai seulement : jeton que le navigateur garde pour relier une demande d'atelier. */
    private String trialToken;

    /** Populated only for magic-link authentication — front-end redirect target. */
    private String redirectUrl;

    private List<String> activeModules;

    /** Type de l'atelier (AUTO, MOTO, CYCLE, MULTI) : le front dit « vélo » au lieu de « véhicule ». */
    private String garageType;

    /**
     * E-mail de l'administrateur qui observe ce compte via « voir en tant que ».
     * {@code null} pour une session normale — le front s'en sert pour afficher le bandeau
     * d'usurpation et le bouton de retour.
     */
    private String impersonatedBy;

    /** Atelier d'essai : heure à laquelle il sera supprimé ({@code null} pour un vrai compte). */
    private java.time.OffsetDateTime demoExpiresAt;

    /** Horodatage d'expiration du jeton d'usurpation (epoch ms), pour le compte à rebours du bandeau. */
    private Long impersonationExpiresAt;

    /**
     * Mot de passe correct, mais un second facteur est exigé (comptes ADMIN) : la réponse ne
     * porte alors ni jeton de session ni cookie, seulement {@link #mfaToken}, à présenter avec le
     * code sur {@code /auth/mfa/verify}.
     */
    private Boolean mfaRequired;

    /** Aucune application d'authentification n'est encore associée : passer par {@code /auth/mfa/setup}. */
    private Boolean mfaSetupRequired;

    /** Jeton intermédiaire valable cinq minutes, inutilisable comme jeton de session. */
    private String mfaToken;
}
