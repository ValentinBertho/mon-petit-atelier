package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Garage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface GarageRepository extends JpaRepository<Garage, UUID> {

    Optional<Garage> findByid(UUID id);

    Optional<Garage> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySiret(String siret);
}
