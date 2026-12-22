package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.QuoteStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;

@Repository
public interface QuoteRepository extends JpaRepository<Quote, UUID> {

    /**
     * Liste complète (recherche transverse, export). Précharge tout ce que le rendu d'une ligne
     * touche : sans cela, chaque devis réveillait son client, son véhicule et ses lignes une par
     * une — 1 + 3N requêtes.
     */
    @EntityGraph(attributePaths = {"client", "vehicle", "lines"})
    List<Quote> findByGarageId(UUID garageId);

    Optional<Quote> findByIdAndGarageId(UUID id, UUID garageId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"client"})
    List<Quote> findByGarageIdAndStatus(UUID garageId, QuoteStatus status);

    /** Demandes de devis faites depuis l'espace client, pas encore chiffrées. */
    List<Quote> findByGarageIdAndStatusAndRequestedByClientTrue(UUID garageId, QuoteStatus status);

    /** Devis complémentaires acceptés dont les lignes n'ont pas rejoint l'OR. */
    List<Quote> findByGarageIdAndStatusAndComplementaryTrueAndLinesAddedToOrderAtIsNull(UUID garageId, QuoteStatus status);

    /**
     * Devis acceptés dont rien n'est sorti : ni OR, ni facture. Les devis complémentaires ont leur
     * propre suivi.
     */
    @Query("SELECT q FROM Quote q LEFT JOIN FETCH q.client LEFT JOIN FETCH q.vehicle LEFT JOIN FETCH q.appointment "
            + "WHERE q.garage.id = :garageId AND q.status = com.monpetitatelier.entity.enums.QuoteStatus.ACCEPTED "
            + "AND q.complementary = false AND q.repairOrder IS NULL AND q.signedAt >= :from "
            + "AND NOT EXISTS (SELECT i.id FROM Invoice i WHERE i.quote = q "
            + "  AND i.status <> com.monpetitatelier.entity.enums.InvoiceStatus.CANCELLED)")
    List<Quote> findAcceptedWithoutFollowUp(@Param("garageId") UUID garageId, @Param("from") java.time.LocalDateTime from);

    /**
     * Liste paginée de l'écran Devis. Seules les associations {@code @ManyToOne} entrent dans le
     * graphe : y ajouter la collection {@code lines} forcerait Hibernate à paginer en mémoire
     * après avoir tout chargé. Les lignes sont préchargées par lot ({@code @BatchSize} sur
     * {@link com.monpetitatelier.entity.Quote}), ce qui donne une requête supplémentaire par page
     * au lieu d'une par devis.
     */
    @EntityGraph(attributePaths = {"client", "vehicle", "repairOrder", "appointment"})
    Page<Quote> findByGarageId(UUID garageId, Pageable pageable);

    List<Quote> findByClientId(UUID clientId);

    List<Quote> findByClientIdIn(Collection<UUID> clientIds);

    List<Quote> findByClientIdAndGarageIdOrderByCreatedAtDesc(UUID clientId, UUID garageId);

    Optional<Quote> findFirstByRepairOrderIdAndStatusOrderByCreatedAtDesc(UUID repairOrderId, QuoteStatus status);

    Optional<Quote> findFirstByRepairOrderIdAndStatusNotOrderByCreatedAtDesc(UUID repairOrderId, QuoteStatus status);

    Optional<Quote> findFirstByRepairOrderIdOrderByCreatedAtDesc(UUID repairOrderId);

    /** Un OR peut avoir plusieurs devis (d'origine, puis d'inspection) : le plus récent non annulé. */
    default Optional<Quote> findForRepairOrder(UUID repairOrderId) {
        return findFirstByRepairOrderIdAndStatusNotOrderByCreatedAtDesc(repairOrderId, QuoteStatus.CANCELLED)
                .or(() -> findFirstByRepairOrderIdOrderByCreatedAtDesc(repairOrderId));
    }

    /** Le devis à rappeler sur la facture d'un OR : d'abord celui que le client a accepté. */
    default Optional<Quote> findForInvoicing(UUID repairOrderId) {
        return findFirstByRepairOrderIdAndStatusOrderByCreatedAtDesc(repairOrderId, QuoteStatus.ACCEPTED)
                .or(() -> findForRepairOrder(repairOrderId));
    }

    /** Le plus récent : un devis révisé et sa révision partagent le même rendez-vous. */
    Optional<Quote> findFirstByAppointmentIdOrderByCreatedAtDesc(UUID appointmentId);

    @Query("SELECT q.quoteNumber FROM Quote q WHERE q.garage.id = :garageId AND q.quoteNumber LIKE :pattern ORDER BY q.quoteNumber DESC")
    List<String> findQuoteNumbersByGarageIdAndPattern(@Param("garageId") UUID garageId, @Param("pattern") String pattern);

    @Query("SELECT COUNT(q) FROM Quote q WHERE q.garage.id = :garageId AND q.status IN ('DRAFT', 'SENT')")
    long countPendingByGarageId(@Param("garageId") UUID garageId);

    List<Quote> findByStatusAndValidUntil(QuoteStatus status, LocalDate validUntil);

    List<Quote> findByStatusAndValidUntilBefore(QuoteStatus status, LocalDate date);

    /** Quotes in SENT status sent at a specific day (for J+2, J+5 followups). */
    @Query("SELECT q FROM Quote q WHERE q.status = 'SENT' AND q.sentAt IS NOT NULL AND CAST(q.sentAt AS date) = :sentDate")
    List<Quote> findSentOn(@Param("sentDate") LocalDate sentDate);

    /** La révision qui a remplacé ce devis, s'il a été révisé. */
    java.util.Optional<Quote> findFirstByRevisionOfId(java.util.UUID revisionOfId);
}
