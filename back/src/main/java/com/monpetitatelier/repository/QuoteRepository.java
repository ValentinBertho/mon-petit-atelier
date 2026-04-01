package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.QuoteStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;

@Repository
public interface QuoteRepository extends JpaRepository<Quote, UUID> {

    List<Quote> findByGarageId(UUID garageId);

    Optional<Quote> findByIdAndGarageId(UUID id, UUID garageId);

    Page<Quote> findByGarageId(UUID garageId, Pageable pageable);

    List<Quote> findByClientId(UUID clientId);

    List<Quote> findByClientIdAndGarageIdOrderByCreatedAtDesc(UUID clientId, UUID garageId);

    Optional<Quote> findByRepairOrderId(UUID repairOrderId);

    Optional<Quote> findByAppointmentId(UUID appointmentId);

    @Query("SELECT q.quoteNumber FROM Quote q WHERE q.garage.id = :garageId AND q.quoteNumber LIKE :pattern ORDER BY q.quoteNumber DESC")
    List<String> findQuoteNumbersByGarageIdAndPattern(@Param("garageId") UUID garageId, @Param("pattern") String pattern);

    @Query("SELECT COUNT(q) FROM Quote q WHERE q.garage.id = :garageId AND q.status IN ('DRAFT', 'SENT')")
    long countPendingByGarageId(@Param("garageId") UUID garageId);

    List<Quote> findByStatusAndValidUntil(QuoteStatus status, LocalDate validUntil);

    List<Quote> findByStatusAndValidUntilBefore(QuoteStatus status, LocalDate date);

    /** Quotes in SENT status sent at a specific day (for J+2, J+5 followups). */
    @Query("SELECT q FROM Quote q WHERE q.status = 'SENT' AND q.sentAt IS NOT NULL AND CAST(q.sentAt AS date) = :sentDate")
    List<Quote> findSentOn(@Param("sentDate") LocalDate sentDate);
}
