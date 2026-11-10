package com.monpetitatelier.repository;

import com.monpetitatelier.entity.VehicleReception;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleReceptionRepository extends JpaRepository<VehicleReception, UUID> {

    List<VehicleReception> findByGarageIdAndVehicleIdOrderByCreatedAtDesc(UUID garageId, UUID vehicleId);

    List<VehicleReception> findByRepairOrderId(UUID repairOrderId);

    Optional<VehicleReception> findByIdAndGarageId(UUID id, UUID garageId);

    @Query("SELECT vr FROM VehicleReception vr WHERE vr.client.id = :clientId ORDER BY vr.performedAt DESC")
    List<VehicleReception> findByClientId(@Param("clientId") UUID clientId);

    @Query("SELECT vr FROM VehicleReception vr WHERE vr.client.id IN :clientIds ORDER BY vr.performedAt DESC")
    List<VehicleReception> findByClientIdIn(@Param("clientIds") Collection<UUID> clientIds);
}
