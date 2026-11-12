package com.monpetitatelier.dto.response;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une chose qui mérite l'attention de l'atelier aujourd'hui, avec la fiche à ouvrir pour la régler.
 *
 * @param type       PART_LATE, PART_NO_DATE, TO_INVOICE, QUOTE_EXPIRING, QUOTE_SLEEPING,
 *                   INVOICE_OVERDUE ou APPOINTMENT_TO_CONFIRM
 * @param severity   HIGH (à faire aujourd'hui) ou MEDIUM
 * @param targetType REPAIR_ORDER, QUOTE, INVOICE ou APPOINTMENT
 * @param since      depuis quand la situation dure (ou, pour une échéance, sa date)
 */
public record AttentionItemResponse(
        String type,
        String severity,
        String title,
        String detail,
        String targetType,
        UUID targetId,
        LocalDate since) {
}
