package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<Client, UUID>, JpaSpecificationExecutor<Client> {

    /** Active (non-archived) clients for a garage. */
    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId)")
    List<Client> findByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE c.id = :clientId AND g.id = :garageId")
    Optional<Client> findByIdAndGarageId(@Param("clientId") UUID id, @Param("garageId") UUID garageId);

    /** Active (non-archived) clients for a garage, paginated. */
    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId)")
    Page<Client> findByGarageId(@Param("garageId") UUID garageId, Pageable pageable);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId) " +
           "AND LOWER(c.lastName) LIKE LOWER(CONCAT('%', :lastName, '%'))")
    List<Client> findByGarageIdAndLastNameContainingIgnoreCase(@Param("garageId") UUID garageId,
                                                                @Param("lastName") String lastName);

    @Query("SELECT DISTINCT c FROM Client c JOIN c.garages g " +
           "LEFT JOIN c.vehicles v " +
           "WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId) " +
           "AND (" +
           "  LOWER(c.lastName) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "  OR LOWER(c.firstName) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "  OR LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "  OR c.phone LIKE CONCAT('%', :query, '%') " +
           "  OR REPLACE(REPLACE(UPPER(v.registrationNumber), '-', ''), ' ', '') LIKE CONCAT('%', REPLACE(REPLACE(UPPER(:query), '-', ''), ' ', ''), '%')" +
           ") " +
           "ORDER BY c.lastName, c.firstName")
    List<Client> searchByMultipleFields(@Param("garageId") UUID garageId, @Param("query") String query);

    Optional<Client> findByUserId(UUID userId);

    @Modifying
    @Query("UPDATE Client c SET c.user = null WHERE c.user.id = :userId")
    void clearUserReference(@Param("userId") UUID userId);

    @Query("SELECT COUNT(c) FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId)")
    long countByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND NOT EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId) " +
           "AND LOWER(c.email) = LOWER(:email)")
    Optional<Client> findByGarageIdAndEmailIgnoreCase(@Param("garageId") UUID garageId,
                                                       @Param("email") String email);

    Optional<Client> findByEmail(String email);

    Optional<Client> findByUnsubscribeToken(String token);

    Optional<Client> findByPhone(String phone);

    @Query("SELECT DISTINCT c FROM Client c JOIN c.vehicles v WHERE v.registrationNumber = :registrationNumber")
    Optional<Client> findByVehicleRegistrationNumber(@Param("registrationNumber") String registrationNumber);

    /** Clients archived by a specific garage. */
    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId " +
           "AND EXISTS (SELECT ag FROM c.archivedByGarages ag WHERE ag.id = :garageId) " +
           "ORDER BY c.firstName, c.lastName")
    List<Client> findArchivedByGarageId(@Param("garageId") UUID garageId);

    /** RGPD: clients whose data retention period has expired. */
    @Query("SELECT c FROM Client c WHERE c.dataRetentionUntil IS NOT NULL AND c.dataRetentionUntil < :now AND c.anonymized = false")
    List<Client> findExpiredDataRetention(@Param("now") java.time.LocalDateTime now);
}
