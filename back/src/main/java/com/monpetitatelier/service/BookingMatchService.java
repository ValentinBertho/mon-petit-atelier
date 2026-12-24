package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.BookingMatchResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.NoteEntityType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.util.AuditAction;
import com.monpetitatelier.util.WorkshopClock;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Rapproche la personne qui a réservé en ligne de la fiche que le garage avait déjà.
 *
 * <p>Un client importé sans e-mail, ou qui a changé d'adresse, réserve avec une fiche neuve. C'est au
 * garage de dire si c'est la même personne ou si la voiture a changé de mains. Rien n'est fait d'office :
 * réunir deux fiches ouvre les devis et factures de l'une à la personne de l'autre.
 */
@Service
@RequiredArgsConstructor
public class BookingMatchService {

    private static final Set<AppointmentStatus> CLOSED = Set.of(AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW);

    /** Tout ce qui suit la fiche gardée, par sa colonne {@code client_id}. */
    private static final List<String> CLIENT_TABLES = List.of("vehicles", "appointments", "quotes", "repair_orders",
            "invoices", "vehicle_receptions", "magic_links", "consent_history");

    private final AppointmentService appointmentService;
    private final InternalNoteService internalNoteService;
    private final AuditLogService auditLogService;
    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;

    private record Match(boolean byVehicle, Appointment appointment, Client booker, Client other) {}

    @Transactional(readOnly = true)
    public Optional<BookingMatchResponse> find(UUID garageId, UUID appointmentId) {
        return search(garageId, appointmentId).map(match -> new BookingMatchResponse(
                match.byVehicle() ? "VEHICLE" : "PHONE",
                match.other().getId(),
                fullName(match.other()),
                match.other().getPhone(),
                match.other().getEmail(),
                match.byVehicle() ? match.appointment().getVehicle().getDisplayLabel() : null,
                match.appointment().getDeclaredVehicle(),
                samePhone(match.booker(), match.other()),
                !(hasIssuedInvoice(match.booker()) && hasIssuedInvoice(match.other()))));
    }

    /**
     * « C'est la même personne ». La fiche gardée est celle qui a des factures émises, sinon la plus
     * ancienne : une facture émise ne change pas de client. Elle prend l'e-mail, vérifié par le code, et
     * l'espace client de la personne qui a réservé. Ce qui est remplacé reste écrit dans une note interne.
     *
     * @param otherClientId fiche affichée au moment du clic
     */
    @Transactional
    public void merge(UUID garageId, UUID appointmentId, UUID otherClientId, UUID authorId) {
        Match match = confirmed(garageId, appointmentId, otherClientId);
        Client booker = match.booker();
        Client other = match.other();
        boolean bookerInvoiced = hasIssuedInvoice(booker);
        boolean otherInvoiced = hasIssuedInvoice(other);
        if (bookerInvoiced && otherInvoiced) {
            throw new ConflictException("Ces deux fiches ont chacune des factures émises : elles ne peuvent pas être réunies.");
        }
        boolean keepBooker = bookerInvoiced || (!otherInvoiced && booker.getCreatedAt().isBefore(other.getCreatedAt()));
        Client kept = keepBooker ? booker : other;
        Client absorbed = keepBooker ? other : booker;

        String otherPhone = other.getPhone();
        String otherEmail = other.getEmail();
        kept.setEmail(booker.getEmail());
        kept.setPhone(firstFilled(booker.getPhone(), other.getPhone()));
        kept.setUser(booker.getUser());
        if (address(kept).isEmpty()) {
            kept.setAddressLine1(absorbed.getAddressLine1());
            kept.setZipCode(absorbed.getZipCode());
            kept.setCity(absorbed.getCity());
        }
        kept.setCompanyName(firstFilled(kept.getCompanyName(), absorbed.getCompanyName()));
        kept.setSiren(firstFilled(kept.getSiren(), absorbed.getSiren()));
        kept.setVatNumber(firstFilled(kept.getVatNumber(), absorbed.getVatNumber()));
        if (kept.getConsentDate() == null) kept.setConsentDate(absorbed.getConsentDate());
        kept.setEmailOptOut(kept.isEmailOptOut() || absorbed.isEmailOptOut());
        kept.setArchived(false);
        kept.setArchivedAt(null);
        kept.getArchivedByGarages().clear();

        List<String> note = new ArrayList<>();
        note.add("Deux fiches réunies après une réservation en ligne.");
        addReplaced(note, "Autre nom", fullName(absorbed), fullName(kept));
        addReplaced(note, "Autre téléphone", otherPhone, kept.getPhone());
        addReplaced(note, "Autre e-mail", otherEmail, kept.getEmail());
        addReplaced(note, "Autre adresse", address(absorbed), address(kept));
        addReplaced(note, "Notes de l'autre fiche", absorbed.getNotes(), kept.getNotes());
        internalNoteService.create(garageId, NoteEntityType.CLIENT, kept.getId(), String.join("\n", note), authorId, false);

        moveEverything(absorbed.getId(), kept.getId());
        auditLogService.logCurrentUser(garageId, AuditAction.CLIENT_MERGED, AuditAction.ENTITY_CLIENT,
                kept.getId().toString(), "Deux fiches client réunies après une réservation en ligne (fiche "
                        + absorbed.getId() + " reprise) — garage=" + garageId);
    }

    /** « La voiture est à lui maintenant ». Devis, factures et réparations passés restent à l'ancien propriétaire. */
    @Transactional
    public void transferVehicle(UUID garageId, UUID appointmentId, UUID previousOwnerId) {
        Match match = confirmed(garageId, appointmentId, previousOwnerId);
        if (!match.byVehicle()) {
            throw new BadRequestException("Le véhicule de ce rendez-vous est déjà sur la bonne fiche.");
        }
        Vehicle vehicle = match.appointment().getVehicle();
        vehicle.setClient(match.booker());
        entityManager.flush();
        forgetDeclaredVehicles(match.booker().getId());
        auditLogService.logCurrentUser(garageId, AuditAction.VEHICLE_OWNER_CHANGED, AuditAction.ENTITY_VEHICLE,
                vehicle.getId().toString(), "Véhicule passé sur la fiche d'un autre client après une réservation en ligne"
                        + " — garage=" + garageId);
    }

    private Optional<Match> search(UUID garageId, UUID appointmentId) {
        Appointment appointment = appointmentService.getAppointmentById(appointmentId, garageId);
        if (!appointment.isBookedOnline() || CLOSED.contains(appointment.getStatus())) return Optional.empty();

        Client booker = appointment.getClient();
        Vehicle vehicle = appointment.getVehicle();
        if (vehicle != null && !vehicle.getClient().getId().equals(booker.getId())) {
            return Optional.of(new Match(true, appointment, booker, vehicle.getClient()));
        }
        if (appointment.getStartTime().isBefore(WorkshopClock.now())) return Optional.empty();
        return clientRepository.findByGarageId(garageId).stream()
                .filter(client -> !client.getId().equals(booker.getId()) && samePhone(client, booker))
                .min(Comparator.comparing(Client::getCreatedAt))
                .map(client -> new Match(false, appointment, booker, client));
    }

    private Match confirmed(UUID garageId, UUID appointmentId, UUID otherClientId) {
        return search(garageId, appointmentId)
                .filter(match -> match.other().getId().equals(otherClientId))
                .orElseThrow(() -> new ConflictException("Les fiches ont changé entre-temps. Rechargez le rendez-vous."));
    }

    private void moveEverything(UUID absorbedId, UUID keptId) {
        entityManager.flush();
        for (String table : CLIENT_TABLES) {
            jdbcTemplate.update("UPDATE " + table + " SET client_id = ? WHERE client_id = ?", keptId, absorbedId);
        }
        jdbcTemplate.update("UPDATE magic_links SET target_id = ? WHERE target_id = ?", keptId, absorbedId);
        jdbcTemplate.update("UPDATE internal_notes SET entity_id = ? WHERE entity_type = 'CLIENT' AND entity_id = ?",
                keptId, absorbedId);
        jdbcTemplate.update("UPDATE notifications SET link_id = ? WHERE link_type = 'CLIENT' AND link_id = ?",
                keptId, absorbedId);
        jdbcTemplate.update("DELETE FROM client_archived_garages WHERE client_id = ?", absorbedId);
        jdbcTemplate.update("DELETE FROM client_garages WHERE client_id = ?", absorbedId);
        jdbcTemplate.update("DELETE FROM clients WHERE id = ?", absorbedId);
        forgetDeclaredVehicles(keptId);
    }

    /** La voiture est désormais sur sa fiche : le client la voit telle que le garage la connaît. */
    private void forgetDeclaredVehicles(UUID clientId) {
        jdbcTemplate.update("UPDATE appointments SET declared_vehicle = NULL WHERE client_id = ? "
                + "AND vehicle_id IN (SELECT id FROM vehicles WHERE client_id = ?)", clientId, clientId);
        entityManager.clear();
    }

    private boolean hasIssuedInvoice(Client client) {
        return invoiceRepository.existsByClientIdAndInvoiceNumberIsNotNull(client.getId());
    }

    private static boolean samePhone(Client one, Client two) {
        String phone = ClientLookupService.normalizePhone(one.getPhone());
        return phone.length() >= 9 && phone.equals(ClientLookupService.normalizePhone(two.getPhone()));
    }

    private static void addReplaced(List<String> note, String label, String value, String kept) {
        if (value != null && !value.isBlank() && !Objects.equals(value, kept)) {
            note.add(label + " : " + value);
        }
    }

    private static String fullName(Client client) {
        return client.getFirstName() + " " + client.getLastName();
    }

    private static String address(Client client) {
        return Stream.of(client.getAddressLine1(), client.getZipCode(), client.getCity())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(" "));
    }

    private static String firstFilled(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }
}
