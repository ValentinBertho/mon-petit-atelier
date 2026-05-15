package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.InternalNoteRequest;
import com.monpetitatelier.dto.request.InternalNoteUpdateRequest;
import com.monpetitatelier.dto.response.InternalNoteResponse;
import com.monpetitatelier.entity.InternalNote;
import com.monpetitatelier.entity.enums.NoteEntityType;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.InternalNoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/notes")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class InternalNoteController {

    private final InternalNoteService noteService;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<InternalNoteResponse>> getNotes(
            @PathVariable UUID garageId,
            @RequestParam NoteEntityType entityType,
            @RequestParam UUID entityId) {
        List<InternalNote> notes = noteService.getNotes(garageId, entityType, entityId);
        return ResponseEntity.ok(notes.stream().map(this::toResponse).collect(Collectors.toList()));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<InternalNoteResponse> createNote(
            @PathVariable UUID garageId,
            @Valid @RequestBody InternalNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        InternalNote note = noteService.create(
                garageId,
                request.getEntityType(),
                request.getEntityId(),
                request.getContent(),
                principal != null ? principal.getId() : null,
                request.isImportant());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(note));
    }

    @PatchMapping("/{noteId}")
    @Transactional
    public ResponseEntity<InternalNoteResponse> updateNote(
            @PathVariable UUID garageId,
            @PathVariable UUID noteId,
            @Valid @RequestBody InternalNoteUpdateRequest request) {
        InternalNote note = noteService.update(noteId, garageId, request.getContent(), request.isImportant());
        return ResponseEntity.ok(toResponse(note));
    }

    @DeleteMapping("/{noteId}")
    @Transactional
    public ResponseEntity<Void> deleteNote(@PathVariable UUID garageId, @PathVariable UUID noteId) {
        noteService.delete(noteId, garageId);
        return ResponseEntity.noContent().build();
    }

    private InternalNoteResponse toResponse(InternalNote note) {
        String authorName = note.getAuthor() != null
                ? note.getAuthor().getFirstName() + " " + note.getAuthor().getLastName()
                : null;
        return InternalNoteResponse.builder()
                .id(note.getId())
                .entityType(note.getEntityType())
                .entityId(note.getEntityId())
                .content(note.getContent())
                .authorName(authorName)
                .important(note.isImportant())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }
}
