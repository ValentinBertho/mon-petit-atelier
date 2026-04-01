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

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId AND c.archived = false")
    List<Client> findByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE c.id = :clientId AND g.id = :garageId")
    Optional<Client> findByIdAndGarageId(@Param("clientId") UUID id, @Param("garageId") UUID garageId);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId AND c.archived = false")
    Page<Client> findByGarageId(@Param("garageId") UUID garageId, Pageable pageable);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId AND c.archived = false AND LOWER(c.lastName) LIKE LOWER(CONCAT('%', :lastName, '%'))")
    List<Client> findByGarageIdAndLastNameContainingIgnoreCase(@Param("garageId") UUID garageId, @Param("lastName") String lastName);

    Optional<Client> findByUserId(UUID userId);

    @Modifying
    @Query("UPDATE Client c SET c.user = null WHERE c.user.id = :userId")
    void clearUserReference(@Param("userId") UUID userId);

    @Query("SELECT COUNT(c) FROM Client c JOIN c.garages g WHERE g.id = :garageId AND c.archived = false")
    long countByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId AND LOWER(c.email) = LOWER(:email) AND c.archived = false")
    Optional<Client> findByGarageIdAndEmailIgnoreCase(@Param("garageId") UUID garageId, @Param("email") String email);

    Optional<Client> findByEmail(String email);

    Optional<Client> findByUnsubscribeToken(String token);

    Optional<Client> findByPhone(String phone);

    @Query("SELECT DISTINCT c FROM Client c JOIN c.vehicles v WHERE v.registrationNumber = :registrationNumber")
    Optional<Client> findByVehicleRegistrationNumber(@Param("registrationNumber") String registrationNumber);

    @Query("SELECT c FROM Client c JOIN c.garages g WHERE g.id = :garageId AND c.archived = true ORDER BY c.archivedAt DESC")
    List<Client> findArchivedByGarageId(@Param("garageId") UUID garageId);
}
