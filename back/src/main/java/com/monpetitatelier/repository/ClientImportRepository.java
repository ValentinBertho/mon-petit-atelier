package com.monpetitatelier.repository;

import com.monpetitatelier.entity.ClientImport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientImportRepository extends JpaRepository<ClientImport, UUID> {

    List<ClientImport> findTop10ByGarageIdOrderByCreatedAtDesc(UUID garageId);

    Optional<ClientImport> findByIdAndGarageId(UUID id, UUID garageId);
}
