package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InvoicePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface InvoicePaymentRepository extends JpaRepository<InvoicePayment, UUID> {

    List<InvoicePayment> findByInvoiceIdOrderByPaymentDateAscCreatedAtAsc(UUID invoiceId);

    /**
     * Règlements encaissés un jour donné par un atelier — base du récap caisse.
     * Les avoirs sont exclus : un remboursement n'est pas une entrée de caisse.
     */
    @Query("""
            SELECT p FROM InvoicePayment p
            JOIN FETCH p.invoice i
            WHERE i.garage.id = :garageId
              AND p.paymentDate = :date
              AND i.type <> com.monpetitatelier.entity.enums.InvoiceType.CREDIT_NOTE
            """)
    List<InvoicePayment> findCashInByGarageAndDate(@Param("garageId") UUID garageId,
                                                   @Param("date") LocalDate date);

    boolean existsByReversalOfId(UUID paymentId);

    /** Tous les règlements d'un atelier, annulations comprises — journal des encaissements. */
    @Query("""
            SELECT p FROM InvoicePayment p
            JOIN FETCH p.invoice i
            WHERE i.garage.id = :garageId
            ORDER BY p.paymentDate ASC, p.createdAt ASC, p.id ASC
            """)
    List<InvoicePayment> findAllByGarage(@Param("garageId") UUID garageId);

    /** Règlements d'une période, tous types de facture confondus — utilisé par l'export FEC. */
    @Query("""
            SELECT p FROM InvoicePayment p
            JOIN FETCH p.invoice i
            WHERE i.garage.id = :garageId
              AND p.paymentDate BETWEEN :start AND :end
            ORDER BY p.paymentDate ASC, p.createdAt ASC
            """)
    List<InvoicePayment> findByGarageAndPeriod(@Param("garageId") UUID garageId,
                                               @Param("start") LocalDate start,
                                               @Param("end") LocalDate end);
}
