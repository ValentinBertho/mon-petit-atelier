package com.monpetitatelier.util;

import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;

/**
 * Vocabulaire du journal d'audit.
 *
 * <p>Forme {@code DOMAINE:ACTION}, filtrable par préfixe depuis {@code GET /admin/audit-logs}.
 * Les libellés contenant {@code CREATE}, {@code DELETE} ou {@code CANCEL} sont colorés par la
 * page admin — les nouveaux suivent la même orthographe pour en bénéficier.
 *
 * <p>Ne sont journalisées que les actions à valeur probante (engagement comptable, sortie de
 * document) ou à risque (effacement, données personnelles). La consultation, la recherche et
 * l'édition d'un brouillon n'y figurent pas : leur volume noierait le reste.
 */
public final class AuditAction {

    private AuditAction() {}

    // ── Devis ────────────────────────────────────────────────────────────────
    public static final String QUOTE_CREATED   = "QUOTE:CREATED";
    public static final String QUOTE_DELETED   = "QUOTE:DELETED";
    public static final String QUOTE_SENT      = "QUOTE:SENT";
    public static final String QUOTE_ACCEPTED  = "QUOTE:ACCEPTED";
    public static final String QUOTE_REFUSED   = "QUOTE:REFUSED";
    public static final String QUOTE_CANCELLED = "QUOTE:CANCELLED";
    public static final String QUOTE_STATUS    = "QUOTE:STATUS_CHANGED";

    // ── Factures et avoirs ───────────────────────────────────────────────────
    public static final String INVOICE_CREATED     = "INVOICE:CREATED";
    public static final String INVOICE_ISSUED      = "INVOICE:ISSUED";
    public static final String INVOICE_CANCELLED   = "INVOICE:CANCELLED";
    public static final String INVOICE_PAYMENT     = "INVOICE:PAYMENT";
    public static final String INVOICE_PAYMENT_CANCELLED = "INVOICE:PAYMENT_CANCELLED";
    public static final String INVOICE_CASH_ARCHIVE = "INVOICE:CASH_ARCHIVE";
    public static final String INVOICE_STATUS      = "INVOICE:STATUS_CHANGED";
    public static final String CREDIT_NOTE_CREATED = "CREDIT_NOTE:CREATED";

    // ── Ordres de réparation ─────────────────────────────────────────────────
    public static final String REPAIR_ORDER_CREATED   = "REPAIR_ORDER:CREATED";
    public static final String REPAIR_ORDER_DELETED   = "REPAIR_ORDER:DELETED";
    public static final String REPAIR_ORDER_COMPLETED = "REPAIR_ORDER:COMPLETED";
    public static final String REPAIR_ORDER_INVOICED  = "REPAIR_ORDER:INVOICED";
    public static final String REPAIR_ORDER_CANCELLED = "REPAIR_ORDER:CANCELLED";
    public static final String REPAIR_ORDER_STATUS    = "REPAIR_ORDER:STATUS_CHANGED";
    public static final String REPAIR_ORDER_QUOTE_ADDED = "REPAIR_ORDER:QUOTE_LINES_ADDED";

    // ── Clients ──────────────────────────────────────────────────────────────
    public static final String CLIENT_CREATED  = "CLIENT:CREATED";
    public static final String CLIENT_LINKED   = "CLIENT:LINKED_TO_GARAGE";
    public static final String CLIENT_UPDATED  = "CLIENT:UPDATED";
    public static final String CLIENT_ARCHIVED = "CLIENT:ARCHIVED";
    public static final String CLIENT_RESTORED = "CLIENT:RESTORED";
    public static final String CLIENT_IMPORTED = "CLIENT:IMPORTED";
    public static final String CLIENT_IMPORT_CANCELLED = "CLIENT:IMPORT_CANCELLED";
    public static final String CLIENT_MERGED   = "CLIENT:MERGED";

    // ── Véhicules ────────────────────────────────────────────────────────────
    public static final String VEHICLE_CREATED  = "VEHICLE:CREATED";
    public static final String VEHICLE_UPDATED  = "VEHICLE:UPDATED";
    public static final String VEHICLE_ARCHIVED = "VEHICLE:ARCHIVED";
    public static final String VEHICLE_RESTORED = "VEHICLE:RESTORED";
    public static final String VEHICLE_DELETED  = "VEHICLE:DELETED";
    public static final String VEHICLE_OWNER_CHANGED = "VEHICLE:OWNER_CHANGED";
    public static final String VEHICLE_HEALTH_FINDING_RESOLVED = "VEHICLE:HEALTH_FINDING_RESOLVED";

    // ── Atelier ──────────────────────────────────────────────────────────────
    public static final String GARAGE_DIRECTORY_LISTED   = "GARAGE:DIRECTORY_LISTED";
    public static final String GARAGE_DIRECTORY_UNLISTED = "GARAGE:DIRECTORY_UNLISTED";

    // ── RGPD ─────────────────────────────────────────────────────────────────
    public static final String GDPR_DATA_EXPORTED     = "GDPR:DATA_EXPORTED";
    public static final String GDPR_CONSENT_UPDATED   = "GDPR:CONSENT_UPDATED";
    public static final String GDPR_CONSENT_WITHDRAWN = "GDPR:CONSENT_WITHDRAWN";
    public static final String GDPR_CLIENT_ANONYMIZED = "GDPR:CLIENT_ANONYMIZED";
    public static final String GDPR_EMAIL_UNSUBSCRIBE = "GDPR:EMAIL_UNSUBSCRIBED";

    /**
     * Acceptation, refus et annulation d'un devis portent leur propre libellé : ce sont eux que
     * l'on vient chercher dans le journal, un {@code STATUS_CHANGED} générique obligerait à
     * filtrer sur le détail.
     */
    public static String forQuoteStatus(QuoteStatus status) {
        return switch (status) {
            case ACCEPTED  -> QUOTE_ACCEPTED;
            case REFUSED   -> QUOTE_REFUSED;
            case CANCELLED -> QUOTE_CANCELLED;
            default        -> QUOTE_STATUS;
        };
    }

    /** Idem pour les trois transitions qui ferment un ordre de réparation. */
    public static String forRepairOrderStatus(RepairOrderStatus status) {
        return switch (status) {
            case COMPLETED -> REPAIR_ORDER_COMPLETED;
            case INVOICED  -> REPAIR_ORDER_INVOICED;
            case CANCELLED -> REPAIR_ORDER_CANCELLED;
            default        -> REPAIR_ORDER_STATUS;
        };
    }

    // ── Types d'entité (colonne entity_type) ─────────────────────────────────
    public static final String ENTITY_QUOTE        = "Quote";
    public static final String ENTITY_INVOICE      = "Invoice";
    public static final String ENTITY_REPAIR_ORDER = "RepairOrder";
    public static final String ENTITY_CLIENT       = "Client";
    public static final String ENTITY_VEHICLE      = "Vehicle";
}
