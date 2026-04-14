package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.NoteEntityType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class InternalNoteResponse {
    private UUID id;
    private NoteEntityType entityType;
    private UUID entityId;
    private String content;
    private String authorName;
    private boolean important;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
