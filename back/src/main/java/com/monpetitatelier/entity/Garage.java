package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.security.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "garages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Garage extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "siret", unique = true)
    private String siret;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "address_line2")
    private String addressLine2;

    @Column(name = "zip_code")
    private String zipCode;

    @Column
    private String city;

    @Column
    private String phone;

    @Column
    private String email;

    @Column(length = 2000)
    private String description;

    @Column(name = "slug", unique = true, nullable = false)
    private String slug;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "garage_type", nullable = false)
    @Builder.Default
    private GarageType garageType = GarageType.AUTO;

    @Column(name = "subscription_plan")
    private String subscriptionPlan;

    @Column(name = "default_tva_rate", precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private java.math.BigDecimal defaultTvaRate = new java.math.BigDecimal("20.00");

    @Column(name = "allowed_tva_rates", nullable = false)
    @Builder.Default
    private String allowedTvaRates = "20.00,10.00,5.50,0.00";

    @Column(name = "tva_intracommunautaire")
    private String tvaIntracommunautaire;

    /** Franchise en base de TVA (art. 293 B du CGI) : pas de TVA facturée, mention légale dédiée sur les documents. */
    @Column(name = "vat_exempt", nullable = false)
    @Builder.Default
    private Boolean vatExempt = false;

    /** Option pour le paiement de la TVA d'après les débits (mention obligatoire si exercée). */
    @Column(name = "vat_on_debits", nullable = false)
    @Builder.Default
    private Boolean vatOnDebits = false;

    /** Médiateur de la consommation (obligation art. L616-1 / R616-1 du Code de la consommation). */
    @Column(name = "mediator_name")
    private String mediatorName;

    @Column(name = "mediator_url")
    private String mediatorUrl;

    @Column(name = "rcs")
    private String rcs;

    @Column(name = "rcs_city")
    private String rcsCity;

    @Column(name = "capital_social")
    private String capitalSocial;

    @Column(name = "legal_form")
    private String legalForm;

    @Column(name = "iban")
    @Convert(converter = EncryptedStringConverter.class)
    private String iban;

    @Column(name = "bic")
    @Convert(converter = EncryptedStringConverter.class)
    private String bic;

    /** Comma-separated list of certifications/badges displayed on the public page. */
    @Column(name = "certifications", length = 1000)
    private String certifications;

    @Column(name = "onboarding_completed", nullable = false)
    @Builder.Default
    private boolean onboardingCompleted = false;

    /**
     * Position de l'atelier, calculée depuis son adresse par {@code GeocodingService}. Vide tant
     * que l'adresse n'a pas été localisée, ou si elle est introuvable.
     */
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    /** Dernière tentative de localisation de l'adresse, réussie ou non. */
    @Column(name = "geocoded_at")
    private java.time.LocalDateTime geocodedAt;

    /** L'atelier accepte d'apparaître dans l'annuaire des ateliers (choix du gérant, décoché par défaut). */
    @Column(name = "directory_listed", nullable = false)
    @Builder.Default
    private boolean directoryListed = false;

    @Column(name = "directory_listed_at")
    private java.time.LocalDateTime directoryListedAt;

    /** Atelier d'essai créé par un visiteur : aucun envoi réel n'en part, il est supprimé à {@code demoExpiresAt}. */
    @Column(name = "demo", nullable = false)
    @Builder.Default
    private boolean demo = false;

    @Column(name = "demo_expires_at")
    private java.time.LocalDateTime demoExpiresAt;

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<User> users = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<GarageService> services = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Availability> availabilities = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ClosureDay> closureDays = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<WorkshopCatalogItem> workshopCatalogItems = new ArrayList<>();

    @ManyToMany(mappedBy = "garages", fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Client> clients = new HashSet<>();

    /**
     * IBAN/BIC chiffrés au repos : si la valeur est encore préfixée "ENC:", le déchiffrement a
     * échoué (FIELD_ENCRYPTION_KEY absente, mal formée ou changée). On ne renvoie jamais le
     * chiffré, qui apparaîtrait tel quel sur les factures PDF et dans les paramètres.
     */
    public String getIban() {
        return EncryptedStringConverter.isCiphertext(iban) ? null : iban;
    }

    public String getBic() {
        return EncryptedStringConverter.isCiphertext(bic) ? null : bic;
    }

    public List<java.math.BigDecimal> getAllowedTvaRatesList() {
        if (allowedTvaRates == null || allowedTvaRates.isBlank()) {
            return List.of();
        }
        return Arrays.stream(allowedTvaRates.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(java.math.BigDecimal::new)
                .toList();
    }

    public void setAllowedTvaRatesList(List<java.math.BigDecimal> rates) {
        if (rates == null || rates.isEmpty()) {
            this.allowedTvaRates = "20.00,10.00,5.50,0.00";
            return;
        }
        this.allowedTvaRates = rates.stream()
                .map(rate -> rate.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                .distinct()
                .sorted()
                .reduce((a, b) -> a + "," + b)
                .orElse("20.00,10.00,5.50,0.00");
    }

    /** Sous-titre des documents PDF, sous le nom de l'atelier. */
    public String getActivityLabel() {
        if (garageType == null) return "Atelier automobile";
        return switch (garageType) {
            case CYCLE -> "Atelier vélo";
            case MOTO -> "Atelier moto";
            case MULTI -> "Atelier auto et vélo";
            default -> "Atelier automobile";
        };
    }
}
