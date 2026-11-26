package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.QuoteStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quotes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Quote extends BaseEntity {

    /** Unique par garage, pas globalement — index quotes_quote_number_garage_uniq (migration 058). */
    @Column(name = "quote_number", nullable = false)
    private String quoteNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuoteStatus status;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    @Column(name = "total_ht", precision = 10, scale = 2)
    private BigDecimal totalHt;

    @Column(name = "total_tva", precision = 10, scale = 2)
    private BigDecimal totalTva;

    @Column(name = "total_ttc", precision = 10, scale = 2)
    private BigDecimal totalTtc;

    @Column(length = 2000)
    private String notes;

    @Column(name = "client_signature_url", columnDefinition = "TEXT")
    private String clientSignatureUrl;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "signature_ip", length = 45)
    private String signatureIp;

    @Column(name = "signature_user_agent", length = 500)
    private String signatureUserAgent;

    @Column(name = "signed_at")
    private java.time.LocalDateTime signedAt;

    /**
     * Devis complémentaire d'un OR en cours (issu d'une inspection) : accepté, ses lignes
     * s'ajoutent à l'OR. Un devis fait à partir des lignes de l'OR, lui, ne s'y ajoute pas.
     */
    @Column(name = "complementary", nullable = false)
    @Builder.Default
    private boolean complementary = false;

    /** Moment où les lignes de ce devis complémentaire ont été ajoutées à l'OR. */
    @Column(name = "lines_added_to_order_at")
    private LocalDateTime linesAddedToOrderAt;

    /** Demande faite par le client depuis son espace : un brouillon que l'atelier doit chiffrer. */
    @Column(name = "requested_by_client", nullable = false)
    @Builder.Default
    private boolean requestedByClient = false;

    /** Message du client à sa demande de devis (jamais imprimé sur le devis). */
    @Column(name = "client_request_message", columnDefinition = "TEXT")
    private String clientRequestMessage;

    /** Raison donnée par le client à son refus, facultative. */
    @Column(name = "refusal_reason", length = 500)
    private String refusalReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repair_order_id")
    private RepairOrder repairOrder;

    /** Devis que celui-ci remplace : il a été créé en révisant un devis déjà envoyé. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revision_of_id")
    private Quote revisionOf;

    // Préchargement par lot : sur une liste paginée, les lignes de tous les documents de la
    // page sont chargées en une requête au lieu d'une par document.
    @BatchSize(size = 50)
    @OneToMany(mappedBy = "quote", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<QuoteLine> lines = new ArrayList<>();
}
