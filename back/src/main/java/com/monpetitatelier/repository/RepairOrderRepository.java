package com.monpetitatelier.repository;

import com.monpetitatelier.entity.RepairOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RepairOrderRepository extends JpaRepository<RepairOrder, UUID> {

    List<RepairOrder> findByGarageId(UUID garageId);

    Optional<RepairOrder> findByIdAndGarageId(UUID id, UUID garageId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"client", "vehicle"})
    List<RepairOrder> findByGarageIdAndStatusIn(UUID garageId, Collection<com.monpetitatelier.entity.enums.RepairOrderStatus> statuses);

    Page<RepairOrder> findByGarageId(UUID garageId, Pageable pageable);

    Optional<RepairOrder> findTopByGarageIdOrderByCreatedAtDesc(UUID garageId);

    List<RepairOrder> findByClientId(UUID clientId);

    List<RepairOrder> findByClientIdIn(Collection<UUID> clientIds);

    List<RepairOrder> findByClientIdAndGarageIdOrderByCreatedAtDesc(UUID clientId, UUID garageId);

    List<RepairOrder> findByVehicleIdAndGarageIdOrderByCreatedAtDesc(UUID vehicleId, UUID garageId);

    /** Un rendez-vous peut avoir un OR annulé puis un autre : on lit d'abord celui qui est actif. */
    Optional<RepairOrder> findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(
            UUID appointmentId, com.monpetitatelier.entity.enums.RepairOrderStatus status);

    Optional<RepairOrder> findFirstByAppointmentIdOrderByCreatedAtDesc(UUID appointmentId);

    default Optional<RepairOrder> findForAppointment(UUID appointmentId) {
        return findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(
                appointmentId, com.monpetitatelier.entity.enums.RepairOrderStatus.CANCELLED)
                .or(() -> findFirstByAppointmentIdOrderByCreatedAtDesc(appointmentId));
    }

    /** OR ouvert à part (sans rendez-vous rattaché) pour ce client dans la période. */
    @Query("SELECT COUNT(r) > 0 FROM RepairOrder r WHERE r.garage.id = :garageId AND r.client.id = :clientId "
            + "AND r.appointment IS NULL AND r.status <> com.monpetitatelier.entity.enums.RepairOrderStatus.CANCELLED "
            + "AND r.createdAt >= :from AND r.createdAt < :to")
    boolean existsUnattachedForClient(@Param("garageId") UUID garageId, @Param("clientId") UUID clientId,
                                      @Param("from") java.time.LocalDateTime from, @Param("to") java.time.LocalDateTime to);

    @Query("SELECT r.orderNumber FROM RepairOrder r WHERE r.garage.id = :garageId AND r.orderNumber LIKE :pattern ORDER BY r.orderNumber DESC")
    List<String> findOrderNumbersByGarageIdAndPattern(@Param("garageId") UUID garageId, @Param("pattern") String pattern);

    @Query("SELECT COUNT(r) FROM RepairOrder r WHERE r.garage.id = :garageId AND r.status = :status")
    long countByGarageIdAndStatus(@Param("garageId") UUID garageId, @Param("status") com.monpetitatelier.entity.enums.RepairOrderStatus status);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE RepairOrder r SET r.vehicle = null WHERE r.vehicle.id IN :vehicleIds")
    void clearVehicleReferences(@Param("vehicleIds") List<UUID> vehicleIds);
}
