package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminGarageNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminGarageNoteRepository extends JpaRepository<AdminGarageNote, UUID> {
    List<AdminGarageNote> findByGarageIdOrderByCreatedAtDesc(UUID garageId);
    Optional<AdminGarageNote> findByIdAndGarageId(UUID id, UUID garageId);
}
