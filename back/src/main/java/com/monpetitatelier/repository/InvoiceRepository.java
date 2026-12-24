package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    /**
     * Liste complète (recherche transverse, export FEC). Même motif que
     * {@link QuoteRepository#findByGarageId(UUID)} : sans préchargement, chaque facture réveillait
     * son client et ses lignes une par une.
     */
    @EntityGraph(attributePaths = {"client", "lines"})
    List<Invoice> findByGarageId(UUID garageId);

    boolean existsByGarageId(UUID garageId);

    /** Vrai si une facture numérotée est au nom de ce client. */
    boolean existsByClientIdAndInvoiceNumberIsNotNull(UUID clientId);

    Optional<Invoice> findByIdAndGarageId(UUID id, UUID garageId);

    /**
     * Liste paginée de l'écran Factures. Comme pour les devis, la collection {@code lines} reste
     * hors du graphe (pagination en mémoire) et se précharge par lot via {@code @BatchSize}.
     */
    @EntityGraph(attributePaths = {"client", "repairOrder", "quote"})
    Page<Invoice> findByGarageId(UUID garageId, Pageable pageable);

    List<Invoice> findByClientId(UUID clientId);

    List<Invoice> findByClientIdIn(Collection<UUID> clientIds);

    List<Invoice> findByGarageIdAndRepairOrderVehicleIdOrderByIssueDateDesc(UUID garageId, UUID vehicleId);

    List<Invoice> findByClientIdAndGarageIdOrderByIssueDateDesc(UUID clientId, UUID garageId);

    Optional<Invoice> findFirstByRepairOrderIdAndStatusNotOrderByCreatedAtDesc(UUID repairOrderId, InvoiceStatus status);

    Optional<Invoice> findFirstByRepairOrderIdOrderByCreatedAtDesc(UUID repairOrderId);

    Optional<Invoice> findFirstByQuoteIdAndStatusNotOrderByCreatedAtDesc(UUID quoteId, InvoiceStatus status);

    Optional<Invoice> findFirstByQuoteIdOrderByCreatedAtDesc(UUID quoteId);

    /** Une facture annulée peut avoir été refaite : la plus récente non annulée. */
    default Optional<Invoice> findForRepairOrder(UUID repairOrderId) {
        return findFirstByRepairOrderIdAndStatusNotOrderByCreatedAtDesc(repairOrderId, InvoiceStatus.CANCELLED)
                .or(() -> findFirstByRepairOrderIdOrderByCreatedAtDesc(repairOrderId));
    }

    default Optional<Invoice> findForQuote(UUID quoteId) {
        return findFirstByQuoteIdAndStatusNotOrderByCreatedAtDesc(quoteId, InvoiceStatus.CANCELLED)
                .or(() -> findFirstByQuoteIdOrderByCreatedAtDesc(quoteId));
    }

    Optional<Invoice> findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(UUID appointmentId, InvoiceStatus status);

    /** Facture saisie à part (sans rendez-vous rattaché) pour ce client dans la période. */
    @Query("SELECT COUNT(i) > 0 FROM Invoice i LEFT JOIN i.repairOrder r LEFT JOIN i.quote q "
            + "WHERE i.garage.id = :garageId AND i.client.id = :clientId "
            + "AND i.appointment IS NULL AND r.appointment IS NULL AND q.appointment IS NULL "
            + "AND i.status <> com.monpetitatelier.entity.enums.InvoiceStatus.CANCELLED "
            + "AND i.type = com.monpetitatelier.entity.enums.InvoiceType.INVOICE "
            + "AND i.createdAt >= :from AND i.createdAt < :to")
    boolean existsUnattachedForClient(@Param("garageId") UUID garageId, @Param("clientId") UUID clientId,
                                      @Param("from") java.time.LocalDateTime from, @Param("to") java.time.LocalDateTime to);

    List<Invoice> findByGarageIdAndStatusInAndDueDateBefore(UUID garageId, List<InvoiceStatus> statuses, LocalDate dueDate);

    /** Invoices fully paid on a given day (for the end-of-day cash closing). */
    List<Invoice> findByGarageIdAndStatusAndPaymentDate(UUID garageId, InvoiceStatus status, LocalDate paymentDate);

    /** Cross-garage: find all ISSUED/SENT invoices past their due date (for OVERDUE scheduler). */
    List<Invoice> findByStatusInAndDueDateBefore(List<InvoiceStatus> statuses, LocalDate dueDate);

    @Query("SELECT i.invoiceNumber FROM Invoice i WHERE i.garage.id = :garageId AND i.invoiceNumber LIKE :pattern ORDER BY i.invoiceNumber DESC")
    List<String> findInvoiceNumbersByGarageIdAndPattern(@Param("garageId") UUID garageId, @Param("pattern") String pattern);

    @Query("SELECT COALESCE(SUM(i.totalTtc), 0) FROM Invoice i WHERE i.garage.id = :garageId AND i.issueDate BETWEEN :startDate AND :endDate AND i.status <> 'CANCELLED'")
    BigDecimal sumTurnoverByGarageAndPeriod(@Param("garageId") UUID garageId,
                                            @Param("startDate") LocalDate startDate,
                                            @Param("endDate") LocalDate endDate);

    @Query("SELECT COALESCE(SUM(i.totalTtc), 0) FROM Invoice i WHERE i.garage.id = :garageId AND i.status IN ('ISSUED','OVERDUE','PAID')")
    BigDecimal sumTotalInvoiced(@Param("garageId") UUID garageId);

    @Query("SELECT COALESCE(SUM(i.totalTtc), 0) FROM Invoice i WHERE i.garage.id = :garageId AND i.status = 'PAID'")
    BigDecimal sumTotalCollected(@Param("garageId") UUID garageId);

    /**
     * Reste à payer des factures échues, calculé comme la carte « À traiter aujourd'hui »
     * ({@code AttentionService}) : émise, en retard ou partiellement payée, échéance passée,
     * TTC moins les règlements déjà reçus. Ne compter que le statut {@code OVERDUE} laissait de
     * côté une facture échue avec acompte (elle reste {@code PARTIALLY_PAID}) et celle que le
     * passage quotidien en retard n'avait pas encore traitée : la tuile affichait 0 € pendant que
     * la carte listait l'impayé.
     */
    @Query("SELECT COALESCE(SUM(i.totalTtc - COALESCE(i.depositAmount, 0)), 0) FROM Invoice i "
            + "WHERE i.garage.id = :garageId AND i.type = com.monpetitatelier.entity.enums.InvoiceType.INVOICE "
            + "AND i.status IN ('ISSUED','OVERDUE','PARTIALLY_PAID') AND i.dueDate < :today")
    BigDecimal sumOverdue(@Param("garageId") UUID garageId, @Param("today") LocalDate today);

    @Query("SELECT COALESCE(SUM(i.totalTtc), 0) FROM Invoice i WHERE i.garage.id = :garageId AND i.repairOrder IS NOT NULL")
    BigDecimal sumRepairOrderRevenue(@Param("garageId") UUID garageId);

    @Query("SELECT COALESCE(SUM(i.totalTtc), 0) FROM Invoice i WHERE i.garage.id = :garageId AND i.quote IS NOT NULL")
    BigDecimal sumQuoteRevenue(@Param("garageId") UUID garageId);

    /** Unpaid invoices sent at a specific day (for J+3, J+7, J+14 reminders). */
    @Query("SELECT i FROM Invoice i WHERE i.status IN ('ISSUED', 'OVERDUE') AND i.sentAt IS NOT NULL AND CAST(i.sentAt AS date) = :sentDate")
    List<Invoice> findUnpaidSentOn(@Param("sentDate") LocalDate sentDate);

    boolean existsByCreditNoteForInvoiceId(UUID invoiceId);

    Optional<Invoice> findByCreditNoteForInvoiceId(UUID invoiceId);
}
