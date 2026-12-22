package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.CommunicationChannel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Fiche client d'un atelier.
 *
 * <p>Une fiche appartient à <b>un seul</b> atelier (contrainte {@code uq_client_garages_client},
 * migration 060) : notes, coordonnées et archivage ne se partagent pas d'un atelier à l'autre. La
 * même personne cliente de deux ateliers a deux fiches, reliées au même compte portail
 * ({@link #user}) pour qu'elle retrouve tous ses ateliers en un seul endroit.
 */
@Entity
@Table(name = "clients")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Client extends BaseEntity {

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column
    private String email;

    @Column
    private String phone;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "zip_code")
    private String zipCode;

    @Column
    private String city;

    /** Client professionnel : raison sociale, reprise comme acheteur sur la facture. */
    @Column(name = "company_name", length = 200)
    private String companyName;

    /** SIREN du client professionnel, mention obligatoire de la facturation électronique. */
    @Column(name = "siren", length = 9)
    private String siren;

    /** Numéro de TVA intracommunautaire du client professionnel. */
    @Column(name = "vat_number", length = 20)
    private String vatNumber;

    @Column(length = 1000)
    private String notes;

    // GDPR - Consent Management
    @Column(name = "consent_given")
    private boolean consentGiven;

    @Column(name = "consent_date")
    private LocalDateTime consentDate;

    @Column(name = "consent_withdrawn_date")
    private LocalDateTime consentWithdrawnDate;

    // GDPR - Marketing Preferences
    @Column(name = "marketing_consent")
    @Builder.Default
    private boolean marketingConsent = false;

    @Column(name = "marketing_consent_date")
    private LocalDateTime marketingConsentDate;

    // Communication Preferences
    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_communication_channel", length = 20)
    @Builder.Default
    private CommunicationChannel preferredCommunicationChannel = CommunicationChannel.EMAIL;

    // GDPR - Data Retention
    @Column(name = "data_retention_until")
    private LocalDateTime dataRetentionUntil;

    @Column(name = "anonymized")
    @Builder.Default
    private boolean anonymized = false;

    @Column(name = "archived")
    @Builder.Default
    private boolean archived = false;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @Column(name = "email_opt_out")
    @Builder.Default
    private boolean emailOptOut = false;

    @Column(name = "unsubscribe_token", length = 64)
    private String unsubscribeToken;

    /** Toute fiche reçoit un jeton à sa création : sans lui, les e-mails de relance partent sans lien de désinscription. */
    @PrePersist
    void ensureUnsubscribeToken() {
        if (unsubscribeToken == null && !anonymized) {
            byte[] bytes = new byte[32];
            new java.security.SecureRandom().nextBytes(bytes);
            unsubscribeToken = java.util.HexFormat.of().formatHex(bytes);
        }
    }

    // Granular consents (EDPB Guidelines 05/2020)
    @Column(name = "email_transactional_consent")
    @Builder.Default
    private boolean emailTransactionalConsent = true;

    @Column(name = "email_transactional_consent_date")
    private LocalDateTime emailTransactionalConsentDate;

    @Column(name = "push_consent")
    @Builder.Default
    private boolean pushConsent = false;

    @Column(name = "push_consent_date")
    private LocalDateTime pushConsentDate;

    @Column(name = "sms_consent")
    @Builder.Default
    private boolean smsConsent = false;

    @Column(name = "sms_consent_date")
    private LocalDateTime smsConsentDate;

    @Column(name = "analytics_consent")
    @Builder.Default
    private boolean analyticsConsent = false;

    @Column(name = "analytics_consent_date")
    private LocalDateTime analyticsConsentDate;

    // Proof of consent (IP + user-agent at time of consent)
    @Column(name = "consent_ip", length = 45)
    private String consentIp;

    @Column(name = "consent_user_agent", length = 512)
    private String consentUserAgent;

    // Table de jointure héritée de l'ancien modèle partagé ; ne contient plus qu'un atelier.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "client_garages",
            joinColumns = @JoinColumn(name = "client_id"),
            inverseJoinColumns = @JoinColumn(name = "garage_id")
    )
    @Builder.Default
    private Set<Garage> garages = new HashSet<>();

    // Garages that have archived this client (per-garage archiving)
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "client_archived_garages",
            joinColumns = @JoinColumn(name = "client_id"),
            inverseJoinColumns = @JoinColumn(name = "garage_id")
    )
    @Builder.Default
    private Set<Garage> archivedByGarages = new HashSet<>();

    /** Import qui a créé cette fiche, pour pouvoir l'annuler. */
    @Column(name = "import_id")
    private UUID importId;

    /** Compte portail, partagé par les fiches de la même personne dans plusieurs ateliers. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @OneToMany(mappedBy = "client", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Vehicle> vehicles = new ArrayList<>();
}
