package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.GarageActivityResponse;
import com.monpetitatelier.repository.AuditLogRepository;
import com.monpetitatelier.security.GarageAccessValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

/**
 * Journal d'activité de l'atelier : les entrées d'audit rattachées à cet atelier (devis,
 * factures, règlements, OR, clients, véhicules, RGPD), réservées à son gérant.
 */
@RestController
@RequestMapping("/garages/{garageId}/activity")
@PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GarageActivityController {

    /** Familles filtrables, préfixes de {@code AuditAction}. */
    private static final Set<String> CATEGORIES =
            Set.of("QUOTE", "INVOICE", "CREDIT_NOTE", "REPAIR_ORDER", "CLIENT", "VEHICLE", "GDPR", "GARAGE");

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<Page<GarageActivityResponse>> getActivity(
            @PathVariable UUID garageId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String category) {

        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
        if (category != null && CATEGORIES.contains(category)) {
            return ResponseEntity.ok(auditLogRepository
                    .findByGarageIdAndActionStartingWithOrderByCreatedAtDesc(garageId, category + ":", pageable)
                    .map(GarageActivityResponse::from));
        }
        return ResponseEntity.ok(auditLogRepository
                .findByGarageIdOrderByCreatedAtDesc(garageId, pageable)
                .map(GarageActivityResponse::from));
    }
}
