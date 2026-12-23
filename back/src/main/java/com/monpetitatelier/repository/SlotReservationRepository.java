package com.monpetitatelier.repository;

import com.monpetitatelier.entity.SlotReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SlotReservationRepository extends JpaRepository<SlotReservation, UUID> {

    Optional<SlotReservation> findBySessionToken(String sessionToken);

    /** Verrouille la réservation : un double clic attend la fin du premier envoi au lieu de tout créer en double. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM SlotReservation r WHERE r.sessionToken = :token")
    Optional<SlotReservation> findForUpdate(@Param("token") String token);

    /**
     * Count active (non-expired, non-confirmed) holds overlapping a given time slot.
     */
    @Query("SELECT COUNT(r) FROM SlotReservation r " +
           "WHERE r.garageId = :garageId " +
           "AND r.confirmed = false " +
           "AND r.expiresAt > :now " +
           "AND r.startTime < :end " +
           "AND r.endTime > :start")
    long countActiveHolds(
            @Param("garageId") UUID garageId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("now") LocalDateTime now);

    /** Same as countActiveHolds but excludes a specific session token: its own hold never blocks it. */
    @Query("SELECT COUNT(r) FROM SlotReservation r " +
           "WHERE r.garageId = :garageId " +
           "AND r.sessionToken <> :excludedToken " +
           "AND r.confirmed = false " +
           "AND r.expiresAt > :now " +
           "AND r.startTime < :end " +
           "AND r.endTime > :start")
    long countActiveHoldsExcludingToken(
            @Param("garageId") UUID garageId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("now") LocalDateTime now,
            @Param("excludedToken") String excludedToken);

    /**
     * Mises en attente plus anciennes que celle-ci. À la validation du code, seules elles comptent :
     * deux personnes qui retiennent le même créneau au même instant se bloqueraient l'une l'autre.
     */
    @Query("SELECT COUNT(r) FROM SlotReservation r " +
           "WHERE r.garageId = :garageId " +
           "AND r.sessionToken <> :token " +
           "AND r.createdAt < :createdAt " +
           "AND r.confirmed = false " +
           "AND r.expiresAt > :now " +
           "AND r.startTime < :end " +
           "AND r.endTime > :start")
    long countOlderActiveHolds(
            @Param("garageId") UUID garageId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("now") LocalDateTime now,
            @Param("token") String token,
            @Param("createdAt") LocalDateTime createdAt);

    /** Efface les réservations abandonnées et celles qui ont donné un rendez-vous : elles portent des coordonnées. */
    @Modifying
    @Query("DELETE FROM SlotReservation r WHERE (r.confirmed = false AND r.expiresAt < :abandonedBefore) " +
           "OR (r.confirmed = true AND r.expiresAt < :confirmedBefore)")
    int deleteFinished(@Param("abandonedBefore") LocalDateTime abandonedBefore,
                       @Param("confirmedBefore") LocalDateTime confirmedBefore);
}
