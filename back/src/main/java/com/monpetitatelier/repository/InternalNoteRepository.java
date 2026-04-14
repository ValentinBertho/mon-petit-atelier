package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InternalNote;
import com.monpetitatelier.entity.enums.NoteEntityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InternalNoteRepository extends JpaRepository<InternalNote, UUID> {
    List<InternalNote> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(NoteEntityType entityType, UUID entityId);
    List<InternalNote> findByGarageIdAndEntityTypeAndEntityIdOrderByImportantDescCreatedAtDesc(UUID garageId, NoteEntityType entityType, UUID entityId);
}
