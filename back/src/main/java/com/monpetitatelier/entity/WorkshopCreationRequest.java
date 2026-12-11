package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "workshop_creation_requests", indexes = {
        @Index(name = "idx_workshop_request_status", columnList = "status"),
        @Index(name = "idx_workshop_request_email", columnList = "email")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkshopCreationRequest extends BaseEntity {

    @Column(nullable = false, length = 180)
    private String workshopName;

    @Column(nullable = false, length = 120)
    private String contactFirstName;

    @Column(nullable = false, length = 120)
    private String contactLastName;

    @Column(nullable = false, length = 180)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(length = 120)
    private String city;

    @Column(length = 2500)
    private String message;

    /** Type d'atelier choisi à la demande ; absent pour les demandes faites avant la migration 075. */
    @Enumerated(EnumType.STRING)
    @Column(name = "garage_type", length = 20)
    private GarageType garageType;

    /** Réponse à « Comment nous avez-vous connu ? » (clé de la liste) et précision si « autre ». */
    @Column(length = 30)
    private String referral;

    @Column(name = "referral_other", length = 100)
    private String referralOther;

    /** Valeur du paramètre ?source= de la landing (jamais l'adresse de la page d'origine). */
    @Column(length = 40)
    private String campaign;

    /** Jeton aléatoire d'un essai sans inscription fait depuis le même navigateur. */
    @Column(name = "trial_token", length = 64)
    private String trialToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkshopRequestStatus status;

    @Column(length = 2000)
    private String adminNote;
}
