package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.NoteEntityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class InternalNoteRequest {
    @NotNull
    private NoteEntityType entityType;
    @NotNull
    private UUID entityId;
    @NotBlank
    private String content;
    private boolean important = false;
}
