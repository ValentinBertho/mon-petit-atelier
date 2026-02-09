package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<Client, UUID>, JpaSpecificationExecutor<Client> {

    List<Client> findByGarageId(UUID garageId);

    Optional<Client> findByIdAndGarageId(UUID id, UUID garageId);

    Page<Client> findByGarageId(UUID garageId, Pageable pageable);

    List<Client> findByGarageIdAndLastNameContainingIgnoreCase(UUID garageId, String lastName);

    Optional<Client> findByUserId(UUID userId);
}
