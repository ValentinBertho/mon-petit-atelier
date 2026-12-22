package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.ClientImport;

import java.time.LocalDateTime;
import java.util.UUID;

public record ClientImportResponse(UUID id, LocalDateTime createdAt, int clientsCreated, int vehiclesCreated,
                                   LocalDateTime cancelledAt) {

    public static ClientImportResponse of(ClientImport record) {
        return new ClientImportResponse(record.getId(), record.getCreatedAt(), record.getClientsCreated(),
                record.getVehiclesCreated(), record.getCancelledAt());
    }

    /** Fiches retirées, et fiches gardées parce qu'elles ont déjà servi. */
    public record Cancellation(int clientsRemoved, int vehiclesRemoved, int clientsKept, int vehiclesKept) {}
}
