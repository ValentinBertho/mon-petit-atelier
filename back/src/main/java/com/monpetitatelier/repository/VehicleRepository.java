package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Vehicle;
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

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    @Query("SELECT v FROM Vehicle v WHERE v.client.id = :clientId AND v.archived = false")
    List<Vehicle> findByClientId(@Param("clientId") UUID clientId);

    @Query("SELECT v FROM Vehicle v WHERE v.client.id IN :clientIds AND v.archived = false")
    List<Vehicle> findByClientIdIn(@Param("clientIds") Collection<UUID> clientIds);

    /** Parc complet (recherche libre, dé-doublonnage de plaque). Le client sert au rendu et au filtre. */
    @EntityGraph(attributePaths = {"client"})
    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false")
    List<Vehicle> findByGarageId(@Param("garageId") UUID garageId);

    /** Liste paginée du parc. Le client est préchargé : chaque ligne affiche son propriétaire. */
    @EntityGraph(attributePaths = {"client"})
    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false")
    Page<Vehicle> findByGarageId(@Param("garageId") UUID garageId, Pageable pageable);

    Optional<Vehicle> findByIdAndGarageId(UUID id, UUID garageId);

    // NB: registrationNumber/VIN are encrypted at rest (EncryptedStringConverter), so plate lookups
    // CANNOT be done with DB-level REPLACE/UPPER/LIKE (they run on ciphertext). Plate matching is done
    // in Java on decrypted values — see VehicleService.findByGarageAndPlate / searchByPlate.

    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false")
    long countByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = true ORDER BY v.archivedAt DESC")
    List<Vehicle> findArchivedByGarageId(@Param("garageId") UUID garageId);

    /**
     * Véhicules dont le CT tombe dans la fenêtre [from, to] (rappel CT).
     *
     * <p>Les variantes en égalité stricte de date qui existaient ici ne voyaient un véhicule que le
     * jour exact « échéance − daysBefore » : une échéance saisie à 20 jours avec un réglage à 30
     * n'était jamais rencontrée et ne déclenchait aucun rappel. L'idempotence est assurée par
     * {@code ReminderDedupService}, clé sur la date d'échéance.
     */
    @Query("SELECT v FROM Vehicle v WHERE v.archived = false AND v.nextMotDate BETWEEN :from AND :to AND v.client IS NOT NULL")
    List<Vehicle> findByNextMotDateBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Véhicules dont la révision tombe dans la fenêtre [from, to] (rappel entretien). */
    @Query("SELECT v FROM Vehicle v WHERE v.archived = false AND v.nextServiceDate BETWEEN :from AND :to AND v.client IS NOT NULL")
    List<Vehicle> findByNextServiceDateBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Count vehicles for a garage with CT due within the next [from, to] range. */
    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false AND v.nextMotDate BETWEEN :from AND :to")
    long countByGarageIdAndNextMotDateBetween(@Param("garageId") UUID garageId,
                                              @Param("from") LocalDate from,
                                              @Param("to") LocalDate to);

    /** Count active vehicles for a garage that have had no repair order since cutoffDate. */
    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false " +
           "AND NOT EXISTS (SELECT r FROM RepairOrder r WHERE r.vehicle.id = v.id AND r.createdAt >= :cutoff)")
    long countVehiclesWithoutRecentVisit(@Param("garageId") UUID garageId,
                                         @Param("cutoff") java.time.LocalDateTime cutoff);
}
