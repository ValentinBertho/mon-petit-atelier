package com.monpetitatelier.repository;

import com.monpetitatelier.entity.SlotReservation;
import org.springframework.data.jpa.repository.JpaRepository;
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

    /**
     * Same as countActiveHolds but excludes a specific session token (used during OTP confirmation
     * so the confirming session's own hold is not counted against capacity).
     */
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
     * Delete all expired reservations (for scheduled cleanup).
     */
    @Modifying
    @Query("DELETE FROM SlotReservation r WHERE r.expiresAt < :now AND r.confirmed = false")
    int deleteExpiredReservations(@Param("now") LocalDateTime now);
}
