package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.Client;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une chose qui mérite l'attention de l'atelier aujourd'hui, avec la fiche à ouvrir pour la régler.
 *
 * @param type       PART_LATE, PART_NO_DATE, TO_INVOICE, QUOTE_EXPIRING, QUOTE_SLEEPING,
 *                   INVOICE_OVERDUE, APPOINTMENT_TO_CONFIRM, APPOINTMENT_TO_INVOICE,
 *                   APPOINTMENT_INVOICE_DRAFT, QUOTE_TO_START ou LEGAL_INFO_MISSING
 * @param severity   HIGH (à faire aujourd'hui) ou MEDIUM
 * @param targetType REPAIR_ORDER, QUOTE, INVOICE, APPOINTMENT ou SETTINGS
 * @param since      depuis quand la situation dure (ou, pour une échéance, sa date)
 * @param clientPhone téléphone du client à joindre, absent quand la ligne ne le concerne pas
 */
public record AttentionItemResponse(
        String type,
        String severity,
        String title,
        String detail,
        String targetType,
        UUID targetId,
        LocalDate since,
        String clientPhone) {

    public AttentionItemResponse(String type, String severity, String title, String detail,
                                 String targetType, UUID targetId, LocalDate since) {
        this(type, severity, title, detail, targetType, targetId, since, null);
    }

    public AttentionItemResponse withPhoneOf(Client client) {
        String phone = client == null || client.getPhone() == null || client.getPhone().isBlank()
                ? null : client.getPhone().strip();
        return new AttentionItemResponse(type, severity, title, detail, targetType, targetId, since, phone);
    }
}
