package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    List<Appointment> findByGarageIdAndStartTimeBetween(UUID garageId, LocalDateTime start, LocalDateTime end);

    List<Appointment> findByMechanicIdAndStartTimeBetween(UUID mechanicId, LocalDateTime start, LocalDateTime end);

    List<Appointment> findByClientId(UUID clientId);

    List<Appointment> findByClientIdIn(Collection<UUID> clientIds);

    List<Appointment> findByGarageIdAndVehicleIdOrderByStartTimeDesc(UUID garageId, UUID vehicleId);

    List<Appointment> findByGarageIdAndClientIdOrderByStartTimeDesc(UUID garageId, UUID clientId);

    List<Appointment> findByGarageIdAndStatusAndStartTimeBetween(UUID garageId, AppointmentStatus status, LocalDateTime start, LocalDateTime end);

    List<Appointment> findByGarageIdAndStatusInAndStartTimeBetween(UUID garageId, List<AppointmentStatus> statuses, LocalDateTime start, LocalDateTime end);

    @Query("SELECT a FROM Appointment a WHERE a.garage.id = :garageId AND a.status NOT IN ('CANCELLED') AND a.startTime < :end AND a.endTime > :start")
    List<Appointment> findOverlapping(@Param("garageId") UUID garageId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.garage.id = :garageId AND a.status NOT IN ('CANCELLED') AND a.startTime < :end AND a.endTime > :start")
    long countOverlapping(@Param("garageId") UUID garageId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.garage.id = :garageId AND a.status NOT IN ('CANCELLED') AND a.startTime < :end AND a.endTime > :start AND a.id <> :appointmentId")
    long countOverlappingExcludingAppointment(@Param("garageId") UUID garageId,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end,
                                              @Param("appointmentId") UUID appointmentId);

    Optional<Appointment> findByIdAndGarageId(UUID id, UUID garageId);

    /** Avec tout ce qu'une réponse affiche, pour être lu hors transaction. */
    @EntityGraph(attributePaths = {"client", "vehicle", "service", "garage", "mechanic"})
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findWithDetails(@Param("id") UUID id);

    List<Appointment> findByGarageIdAndStartTimeGreaterThanEqualOrderByStartTimeAsc(UUID garageId, LocalDateTime startTime);

    Page<Appointment> findByGarageIdAndStartTimeGreaterThanEqualOrderByStartTimeAsc(
            UUID garageId, LocalDateTime startTime, Pageable pageable);

    Page<Appointment> findByClientIdOrderByStartTimeDesc(UUID clientId, Pageable pageable);

    @Query("SELECT a FROM Appointment a LEFT JOIN FETCH a.service LEFT JOIN FETCH a.vehicle LEFT JOIN FETCH a.garage WHERE a.client.id = :clientId ORDER BY a.startTime DESC")
    List<Appointment> findByClientIdWithDetails(@Param("clientId") UUID clientId, Pageable pageable);

    @Query("SELECT a FROM Appointment a LEFT JOIN FETCH a.service LEFT JOIN FETCH a.vehicle LEFT JOIN FETCH a.garage WHERE a.client.id IN :clientIds ORDER BY a.startTime DESC")
    List<Appointment> findByClientIdInWithDetails(@Param("clientIds") Collection<UUID> clientIds, Pageable pageable);

    long countByGarageId(UUID garageId);

    @Query("SELECT a FROM Appointment a WHERE a.status IN ('CONFIRMED', 'PENDING') AND a.startTime >= :start AND a.startTime <= :end")
    List<Appointment> findAllConfirmedOrPendingBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** For H-2 reminder: appointments starting between now+1h55 and now+2h05. */
    @Query("SELECT a FROM Appointment a WHERE a.status IN ('CONFIRMED', 'PENDING') AND a.startTime >= :from AND a.startTime <= :to")
    List<Appointment> findConfirmedStartingBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Next available confirmed/pending appointments for a garage, used for slot suggestion on cancellation. */
    @Query("SELECT a FROM Appointment a WHERE a.garage.id = :garageId AND a.status NOT IN ('CANCELLED') AND a.startTime >= :from ORDER BY a.startTime ASC")
    List<Appointment> findUpcomingByGarage(@Param("garageId") UUID garageId, @Param("from") LocalDateTime from, Pageable pageable);

    /**
     * Rendez-vous terminés que rien ne rattache à une facturation : ni OR en cours, ni facture émise
     * (directe ou tirée de son devis), ni « rien à facturer ». Un brouillon de facture ne compte pas
     * comme facturé.
     */
    @Query("SELECT a FROM Appointment a LEFT JOIN FETCH a.client LEFT JOIN FETCH a.vehicle LEFT JOIN FETCH a.service "
            + "WHERE a.garage.id = :garageId AND a.status = com.monpetitatelier.entity.enums.AppointmentStatus.COMPLETED "
            + "AND a.billingWaivedAt IS NULL AND a.startTime >= :from "
            + "AND NOT EXISTS (SELECT r.id FROM RepairOrder r WHERE r.appointment = a "
            + "  AND r.status <> com.monpetitatelier.entity.enums.RepairOrderStatus.CANCELLED) "
            + "AND NOT EXISTS (SELECT i.id FROM Invoice i LEFT JOIN i.quote q WHERE (i.appointment = a OR q.appointment = a) "
            + "  AND i.status NOT IN (com.monpetitatelier.entity.enums.InvoiceStatus.CANCELLED, "
            + "    com.monpetitatelier.entity.enums.InvoiceStatus.DRAFT)) "
            + "ORDER BY a.startTime")
    List<Appointment> findCompletedNotBilled(@Param("garageId") UUID garageId, @Param("from") LocalDateTime from);

    /** Travaux déjà prévus ou commencés avec ce client. */
    @Query("SELECT COUNT(a) > 0 FROM Appointment a WHERE a.garage.id = :garageId AND a.client.id = :clientId "
            + "AND (a.status = com.monpetitatelier.entity.enums.AppointmentStatus.IN_PROGRESS "
            + "  OR (a.startTime >= :now AND a.status IN (com.monpetitatelier.entity.enums.AppointmentStatus.PENDING, "
            + "    com.monpetitatelier.entity.enums.AppointmentStatus.CONFIRMED)))")
    boolean hasPlannedWork(@Param("garageId") UUID garageId, @Param("clientId") UUID clientId, @Param("now") LocalDateTime now);

    /** GDPR: null-out vehicle references before vehicle deletion to avoid FK constraint violations. */
    @Modifying
    @Query("UPDATE Appointment a SET a.vehicle = null WHERE a.vehicle.id IN :vehicleIds")
    void clearVehicleReferences(@Param("vehicleIds") List<UUID> vehicleIds);

    boolean existsByServiceId(UUID serviceId);
}
