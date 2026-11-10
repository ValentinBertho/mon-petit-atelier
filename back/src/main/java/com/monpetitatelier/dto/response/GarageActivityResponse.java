package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.AuditLog;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Entrée du journal d'activité telle que la voit le gérant de l'atelier.
 *
 * <p>L'adresse IP n'est pas exposée : elle sert l'enquête de sécurité de la plateforme, pas le
 * suivi de l'atelier, et elle désigne aussi bien ses mécaniciens que ses clients.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GarageActivityResponse {

    /** Suffixe technique « — garage=<uuid> » posé dans le détail pour l'admin plateforme. */
    private static final Pattern GARAGE_SUFFIX = Pattern.compile("\\s*—\\s*garage=[0-9a-fA-F-]{36}");

    private UUID id;
    private LocalDateTime createdAt;
    private String action;
    private String entityType;
    private String entityId;
    private String actor;
    private String detail;

    public static GarageActivityResponse from(AuditLog log) {
        String detail = log.getDetail() == null ? null : GARAGE_SUFFIX.matcher(log.getDetail()).replaceAll("");
        return GarageActivityResponse.builder()
                .id(log.getId())
                .createdAt(log.getCreatedAt())
                .action(log.getAction())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .actor(log.getUserEmail())
                .detail(detail)
                .build();
    }
}
