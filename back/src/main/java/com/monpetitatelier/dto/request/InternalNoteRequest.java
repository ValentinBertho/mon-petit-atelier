package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.NoteEntityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class InternalNoteRequest {
    @NotNull
    private NoteEntityType entityType;
    @NotNull
    private UUID entityId;
    @NotBlank
    private String content;
}
