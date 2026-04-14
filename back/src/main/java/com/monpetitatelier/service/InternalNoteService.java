package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.InternalNote;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.NoteEntityType;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InternalNoteRepository;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InternalNoteService {

    private final InternalNoteRepository noteRepository;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;

    public List<InternalNote> getNotes(UUID garageId, NoteEntityType entityType, UUID entityId) {
        return noteRepository.findByGarageIdAndEntityTypeAndEntityIdOrderByImportantDescCreatedAtDesc(garageId, entityType, entityId);
    }

    @Transactional
    public InternalNote create(UUID garageId, NoteEntityType entityType, UUID entityId, String content, UUID authorId, boolean important) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        User author = authorId != null
                ? userRepository.findById(authorId).orElse(null)
                : null;
        InternalNote note = InternalNote.builder()
                .garage(garage)
                .entityType(entityType)
                .entityId(entityId)
                .content(content)
                .author(author)
                .important(important)
                .build();
        return noteRepository.save(note);
    }

    @Transactional
    public InternalNote update(UUID noteId, UUID garageId, String content, boolean important) {
        InternalNote note = noteRepository.findById(noteId)
                .orElseThrow(() -> new ResourceNotFoundException("InternalNote", "id", noteId));
        if (!note.getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("InternalNote", "id", noteId);
        }
        note.setContent(content);
        note.setImportant(important);
        return noteRepository.save(note);
    }

    @Transactional
    public void delete(UUID noteId, UUID garageId) {
        InternalNote note = noteRepository.findById(noteId)
                .orElseThrow(() -> new ResourceNotFoundException("InternalNote", "id", noteId));
        if (!note.getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("InternalNote", "id", noteId);
        }
        noteRepository.delete(note);
    }
}
