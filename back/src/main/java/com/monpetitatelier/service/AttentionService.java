package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.AttentionItemResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * « À traiter aujourd'hui » : ce que l'atelier ne doit pas laisser filer, trié par urgence.
 * Tout est calculé à la lecture sur les données existantes ; rien n'est stocké ni notifié.
 */
@Service
@RequiredArgsConstructor
public class AttentionService {

    static final int QUOTE_SLEEPING_DAYS = 5;
    static final int QUOTE_EXPIRING_DAYS = 3;
    static final int PART_NO_DATE_DAYS = 3;
    static final int TO_INVOICE_URGENT_DAYS = 3;
    static final int INVOICE_OVERDUE_URGENT_DAYS = 30;
    private static final int APPOINTMENT_HORIZON_DAYS = 30;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("dd/MM 'à' HH'h'mm");

    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final GarageRepository garageRepository;
    private final GarageModuleService garageModuleService;

    /**
     * @param includeFinance faux pour le mécanicien : ni « à facturer » ni impayés, et aucun montant
     */
    @Transactional(readOnly = true)
    public List<AttentionItemResponse> getItems(UUID garageId, boolean includeFinance) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<AttentionItemResponse> items = new ArrayList<>();

        for (RepairOrder order : repairOrderRepository.findByGarageIdAndStatusIn(garageId,
                List.of(RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED))) {
            AttentionItemResponse item = forRepairOrder(order, today, includeFinance);
            if (item != null) items.add(item);
        }
        for (Quote quote : quoteRepository.findByGarageIdAndStatus(garageId, QuoteStatus.SENT)) {
            AttentionItemResponse item = forQuote(quote, today, includeFinance);
            if (item != null) items.add(item);
        }
        for (Quote quote : quoteRepository.findByGarageIdAndStatusAndRequestedByClientTrue(garageId, QuoteStatus.DRAFT)) {
            items.add(forQuoteRequest(quote, today));
        }
        for (Quote quote : quoteRepository.findByGarageIdAndStatusAndComplementaryTrueAndLinesAddedToOrderAtIsNull(
                garageId, QuoteStatus.ACCEPTED)) {
            if (quote.getRepairOrder() == null || invoiceRepository.findByQuoteId(quote.getId()).isPresent()) continue;
            items.add(forAcceptedQuoteOutsideOrder(quote, today, includeFinance));
        }
        if (includeFinance) {
            if (garageModuleService.isModuleEnabled(garageId, GarageModule.COMMERCIAL)) {
                garageRepository.findById(garageId).map(AttentionService::forMissingLegalInfo)
                        .ifPresent(items::add);
            }
            for (Invoice invoice : invoiceRepository.findByGarageIdAndStatusInAndDueDateBefore(garageId,
                    List.of(InvoiceStatus.ISSUED, InvoiceStatus.OVERDUE, InvoiceStatus.PARTIALLY_PAID), today)) {
                if (invoice.getType() == InvoiceType.INVOICE) items.add(forOverdueInvoice(invoice, today));
            }
        }
        for (Appointment appointment : appointmentRepository.findByGarageIdAndStatusAndStartTimeBetween(garageId,
                AppointmentStatus.PENDING, now, now.plusDays(APPOINTMENT_HORIZON_DAYS))) {
            items.add(forPendingAppointment(appointment, now));
        }
        return sort(items);
    }

    /** Les plus urgents d'abord, puis les mentions légales (sans date), puis ce qui traîne depuis le plus longtemps. */
    static List<AttentionItemResponse> sort(List<AttentionItemResponse> items) {
        List<AttentionItemResponse> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing((AttentionItemResponse i) -> "HIGH".equals(i.severity()) ? 0 : 1)
                .thenComparing(AttentionItemResponse::since, Comparator.nullsFirst(Comparator.naturalOrder())));
        return sorted;
    }

    /** Mentions à compléter avant la première facture, pour ne pas le découvrir devant le client. */
    static AttentionItemResponse forMissingLegalInfo(Garage garage) {
        if (isBlank(garage.getSiret())) {
            return new AttentionItemResponse("LEGAL_INFO_MISSING", "HIGH",
                    "SIRET à renseigner : sans lui, aucune facture ne peut être émise",
                    "Paramètres > Informations", "SETTINGS", garage.getId(), null);
        }
        if (isBlank(garage.getMediatorName())) {
            return new AttentionItemResponse("LEGAL_INFO_MISSING", "MEDIUM",
                    "Médiateur de la consommation à renseigner",
                    "Repris sur vos devis et factures · Paramètres > Informations", "SETTINGS", garage.getId(), null);
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    static AttentionItemResponse forRepairOrder(RepairOrder order, LocalDate today, boolean includeFinance) {
        String who = subject(order.getClient(), order.getVehicle() != null ? order.getVehicle().getDisplayLabel() : null);
        if (order.getStatus() == RepairOrderStatus.WAITING_PARTS) {
            LocalDate expected = order.getPartExpectedDate();
            String part = order.getAwaitedPart() != null ? order.getAwaitedPart() : "Pièce";
            if (expected != null && !expected.isAfter(today)) {
                boolean late = expected.isBefore(today);
                String supplier = order.getPartSupplier() != null ? " (" + order.getPartSupplier() + ")" : "";
                return new AttentionItemResponse(late ? "PART_LATE" : "PART_DUE_TODAY", late ? "HIGH" : "MEDIUM",
                        late ? "Pièce en retard : relancer le fournisseur" : "Pièce attendue aujourd'hui",
                        part + supplier + ", prévue le " + expected.format(DAY) + " · " + order.getOrderNumber() + " · " + who,
                        "REPAIR_ORDER", order.getId(), expected);
            }
            LocalDate waitingSince = order.getUpdatedAt() != null ? order.getUpdatedAt().toLocalDate() : today;
            if (expected == null && ChronoUnit.DAYS.between(waitingSince, today) >= PART_NO_DATE_DAYS) {
                return new AttentionItemResponse("PART_NO_DATE", "MEDIUM",
                        "En attente de pièces sans date prévue",
                        order.getOrderNumber() + " · " + who + " · depuis le " + waitingSince.format(DAY),
                        "REPAIR_ORDER", order.getId(), waitingSince);
            }
            return null;
        }
        if (order.getStatus() == RepairOrderStatus.COMPLETED && includeFinance) {
            LocalDate doneOn = order.getUpdatedAt() != null ? order.getUpdatedAt().toLocalDate() : today;
            long days = ChronoUnit.DAYS.between(doneOn, today);
            if (days < 1) return null;
            return new AttentionItemResponse("TO_INVOICE", days >= TO_INVOICE_URGENT_DAYS ? "HIGH" : "MEDIUM",
                    "Travaux terminés, pas encore facturés",
                    order.getOrderNumber() + " · " + who + " · terminé le " + doneOn.format(DAY),
                    "REPAIR_ORDER", order.getId(), doneOn).withPhoneOf(order.getClient());
        }
        return null;
    }

    static AttentionItemResponse forQuote(Quote quote, LocalDate today, boolean includeFinance) {
        String who = subject(quote.getClient(), null);
        String amount = includeFinance && quote.getTotalTtc() != null
                ? " · " + quote.getTotalTtc().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " € TTC" : "";
        LocalDate validUntil = quote.getValidUntil();
        if (validUntil != null && !validUntil.isBefore(today)
                && ChronoUnit.DAYS.between(today, validUntil) <= QUOTE_EXPIRING_DAYS) {
            return new AttentionItemResponse("QUOTE_EXPIRING", "HIGH",
                    "Devis sans réponse, expire le " + validUntil.format(DAY) + " : appeler le client",
                    quote.getQuoteNumber() + " · " + who + amount, "QUOTE", quote.getId(), validUntil).withPhoneOf(quote.getClient());
        }
        if (quote.getSentAt() != null) {
            LocalDate sentOn = quote.getSentAt().toLocalDate();
            if (ChronoUnit.DAYS.between(sentOn, today) >= QUOTE_SLEEPING_DAYS) {
                return new AttentionItemResponse("QUOTE_SLEEPING", "MEDIUM",
                        "Devis sans réponse depuis le " + sentOn.format(DAY),
                        quote.getQuoteNumber() + " · " + who + amount, "QUOTE", quote.getId(), sentOn).withPhoneOf(quote.getClient());
            }
        }
        return null;
    }

    static AttentionItemResponse forQuoteRequest(Quote quote, LocalDate today) {
        LocalDate askedOn = quote.getCreatedAt() != null ? quote.getCreatedAt().toLocalDate() : today;
        String message = quote.getClientRequestMessage() != null && !quote.getClientRequestMessage().isBlank()
                ? " · « " + abbreviate(quote.getClientRequestMessage(), 80) + " »" : "";
        return new AttentionItemResponse("QUOTE_REQUESTED",
                ChronoUnit.DAYS.between(askedOn, today) >= 2 ? "HIGH" : "MEDIUM",
                "Demande de devis d'un client : à chiffrer",
                subject(quote.getClient(), quote.getVehicle() != null ? quote.getVehicle().getDisplayLabel() : null) + message,
                "QUOTE", quote.getId(), askedOn).withPhoneOf(quote.getClient());
    }

    /** Devis complémentaire accepté alors que l'OR était déjà facturé ou annulé. */
    static AttentionItemResponse forAcceptedQuoteOutsideOrder(Quote quote, LocalDate today, boolean includeFinance) {
        String amount = includeFinance && quote.getTotalTtc() != null
                ? " · " + quote.getTotalTtc().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " € TTC" : "";
        LocalDate acceptedOn = quote.getSignedAt() != null ? quote.getSignedAt().toLocalDate() : today;
        return new AttentionItemResponse("QUOTE_ACCEPTED_OUTSIDE_ORDER", "HIGH",
                "Devis accepté hors de l'OR : à facturer à part",
                quote.getQuoteNumber() + " · " + subject(quote.getClient(), null) + amount,
                "QUOTE", quote.getId(), acceptedOn).withPhoneOf(quote.getClient());
    }

    private static String abbreviate(String text, int max) {
        String flat = text.strip().replaceAll("\\s+", " ");
        return flat.length() > max ? flat.substring(0, max - 1) + "…" : flat;
    }

    static AttentionItemResponse forOverdueInvoice(Invoice invoice, LocalDate today) {
        long days = ChronoUnit.DAYS.between(invoice.getDueDate(), today);
        java.math.BigDecimal remaining = invoice.getTotalTtc() == null ? java.math.BigDecimal.ZERO
                : invoice.getTotalTtc().subtract(invoice.getDepositAmount() != null ? invoice.getDepositAmount() : java.math.BigDecimal.ZERO);
        return new AttentionItemResponse("INVOICE_OVERDUE", days > INVOICE_OVERDUE_URGENT_DAYS ? "HIGH" : "MEDIUM",
                "Facture impayée, échue depuis " + days + " jour" + (days > 1 ? "s" : ""),
                invoice.getInvoiceNumber() + " · " + subject(invoice.getClient(), null) + " · reste "
                        + remaining.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €",
                "INVOICE", invoice.getId(), invoice.getDueDate()).withPhoneOf(invoice.getClient());
    }

    static AttentionItemResponse forPendingAppointment(Appointment appointment, LocalDateTime now) {
        boolean soon = appointment.getStartTime().isBefore(now.plusHours(24));
        String vehicle = appointment.getVehicle() != null ? appointment.getVehicle().getDisplayLabel() : null;
        return new AttentionItemResponse("APPOINTMENT_TO_CONFIRM", soon ? "HIGH" : "MEDIUM",
                "Rendez-vous à confirmer, le " + appointment.getStartTime().format(DAY_TIME),
                subject(appointment.getClient(), vehicle),
                "APPOINTMENT", appointment.getId(), appointment.getStartTime().toLocalDate()).withPhoneOf(appointment.getClient());
    }

    private static String subject(Client client, String vehicleLabel) {
        String name = client == null ? "Client"
                : ((client.getFirstName() != null ? client.getFirstName() : "") + " "
                    + (client.getLastName() != null ? client.getLastName() : "")).trim();
        if (name.isEmpty()) name = "Client";
        return vehicleLabel == null || vehicleLabel.isBlank() ? name : name + " · " + vehicleLabel;
    }
}
