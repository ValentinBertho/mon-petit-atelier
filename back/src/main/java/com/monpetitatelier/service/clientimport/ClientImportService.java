package com.monpetitatelier.service.clientimport;

import com.monpetitatelier.dto.response.ClientImportPreviewResponse;
import com.monpetitatelier.dto.response.ClientImportResponse;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.ClientImport;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AutomationSettingsRepository;
import com.monpetitatelier.repository.ClientImportRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.VehicleRepository;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.util.AuditAction;
import com.monpetitatelier.util.SpreadsheetReader;
import com.monpetitatelier.util.WorkshopClock;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reprend les clients et véhicules d'un fichier Excel ou CSV.
 *
 * <p>Aucun e-mail ni SMS ne part à l'import et aucun compte n'est ouvert : l'espace client du client
 * s'ouvrira à son premier lien reçu. Les consentements facultatifs restent à « non ».
 */
@Service
@RequiredArgsConstructor
public class ClientImportService {

    private static final int EXAMPLES = 5;
    private static final int MAX_NOTICES = 200;

    private final GarageRepository garageRepository;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final ClientImportRepository clientImportRepository;
    private final AutomationSettingsRepository automationSettingsRepository;
    private final AuditLogService auditLogService;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<ClientImportResponse> list(UUID garageId) {
        return clientImportRepository.findTop10ByGarageIdOrderByCreatedAtDesc(garageId).stream()
                .map(ClientImportResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public ClientImportPreviewResponse preview(UUID garageId, byte[] file, String fields) {
        Garage garage = garage(garageId);
        ImportTable table = ImportTable.find(SpreadsheetReader.read(file), parseFields(fields));
        boolean ready = isReady(table);
        ImportPlan plan = ready ? plan(garage, table) : new ImportPlan();

        return new ClientImportPreviewResponse(table.sheetName(), table.rows().size(),
                table.columns().stream().map(c -> new ClientImportPreviewResponse.Column(c.index(), c.title(),
                        c.example(), c.field() == null ? null : c.field().name())).toList(),
                ready,
                plan.newClients.size(), plan.newVehicleCount(), plan.recognised.size(), plan.knownVehicles,
                countMotReminders(garageId, plan),
                plan.newClients.stream().limit(EXAMPLES).map(ClientImportService::example).toList(),
                (int) plan.notices.stream().filter(ImportPlan.Notice::skipped).count(),
                (int) plan.notices.stream().filter(n -> !n.skipped()).count(),
                plan.notices.stream().sorted(Comparator.comparing(n -> !n.skipped())).limit(MAX_NOTICES)
                        .map(n -> new ClientImportPreviewResponse.Notice(n.line(), n.name(), n.message(), n.skipped()))
                        .toList());
    }

    @Transactional
    public ClientImportResponse run(UUID garageId, byte[] file, String fields) {
        Garage garage = garage(garageId);
        ImportTable table = ImportTable.find(SpreadsheetReader.read(file), parseFields(fields));
        if (!isReady(table)) {
            throw new BadRequestException("Indiquez la colonne qui contient le nom du client.");
        }
        ImportPlan plan = plan(garage, table);
        if (plan.newClients.isEmpty() && plan.newVehicleCount() == 0) {
            throw new BadRequestException("Rien à importer : ces clients sont déjà dans votre atelier.");
        }

        ClientImport record = clientImportRepository.saveAndFlush(ClientImport.builder().garage(garage)
                .clientsCreated(plan.newClients.size()).vehiclesCreated(plan.newVehicleCount()).build());
        for (ImportPlan.Person person : plan.newClients) {
            person.client.getGarages().add(garage);
            person.client.setImportId(record.getId());
        }
        clientRepository.saveAll(plan.newClients.stream().map(p -> p.client).toList());
        vehicleRepository.saveAll(people(plan).flatMap(p -> p.newVehicles.stream().peek(v -> {
            v.setGarage(garage);
            v.setClient(p.client);
            v.setImportId(record.getId());
        })).toList());

        audit(garageId, AuditAction.CLIENT_IMPORTED, record, String.format("Fichier importé : %d client(s), %d véhicule(s)",
                record.getClientsCreated(), record.getVehiclesCreated()));
        return ClientImportResponse.of(record);
    }

    /** Retire les fiches créées par l'import, sauf celles qui ont déjà servi (rendez-vous, document, message, PV). */
    @Transactional
    public ClientImportResponse.Cancellation cancel(UUID garageId, UUID importId) {
        ClientImport record = clientImportRepository.findByIdAndGarageId(importId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Import", "id", importId));
        if (record.getCancelledAt() != null) {
            throw new ConflictException("Cet import est déjà annulé.");
        }
        int vehicles = jdbcTemplate.update("DELETE FROM vehicles WHERE import_id = ? AND garage_id = ?"
                + unused("vehicle_id", "vehicles", "VEHICLE"), importId, garageId);

        // Un client dont il reste un véhicule, même ajouté à la main depuis, est gardé.
        String unusedClients = "SELECT id FROM clients WHERE import_id = ? AND user_id IS NULL"
                + unused("client_id", "clients", "CLIENT")
                + " AND NOT EXISTS (SELECT 1 FROM vehicles t WHERE t.client_id = clients.id)"
                + " AND NOT EXISTS (SELECT 1 FROM magic_links t WHERE t.client_id = clients.id)";
        List<UUID> clients = jdbcTemplate.queryForList(unusedClients, UUID.class, importId);
        for (String sql : List.of("DELETE FROM client_archived_garages WHERE client_id = ?",
                "DELETE FROM client_garages WHERE client_id = ?", "DELETE FROM consent_history WHERE client_id = ?",
                "DELETE FROM clients WHERE id = ?")) {
            jdbcTemplate.batchUpdate(sql, clients, 500, (statement, id) -> statement.setObject(1, id));
        }

        record.setCancelledAt(LocalDateTime.now());
        audit(garageId, AuditAction.CLIENT_IMPORT_CANCELLED, record, String.format(
                "Import annulé : %d client(s) et %d véhicule(s) retirés", clients.size(), vehicles));
        return new ClientImportResponse.Cancellation(clients.size(), vehicles,
                count("clients", importId), count("vehicles", importId));
    }

    private static String unused(String column, String table, String noteType) {
        return Stream.of("appointments", "quotes", "repair_orders", "invoices", "vehicle_receptions")
                .filter(t -> !(t.equals("invoices") && column.equals("vehicle_id")))
                .map(t -> " AND NOT EXISTS (SELECT 1 FROM " + t + " t WHERE t." + column + " = " + table + ".id)")
                .collect(Collectors.joining())
                + " AND NOT EXISTS (SELECT 1 FROM internal_notes t WHERE t.entity_type = '" + noteType
                + "' AND t.entity_id = " + table + ".id)";
    }

    private int count(String table, UUID importId) {
        return Objects.requireNonNullElse(
                jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE import_id = ?", Integer.class, importId), 0);
    }

    private ImportPlan plan(Garage garage, ImportTable table) {
        return ImportPlan.of(table, garage, clientRepository.findByGarageId(garage.getId()),
                clientRepository.findArchivedByGarageId(garage.getId()), vehicleRepository.findByGarageId(garage.getId()));
    }

    private static boolean isReady(ImportTable table) {
        return table.has(ImportField.LAST_NAME, ImportField.FULL_NAME, ImportField.COMPANY);
    }

    private static Stream<ImportPlan.Person> people(ImportPlan plan) {
        return Stream.concat(plan.newClients.stream(), plan.recognised.stream());
    }

    private int countMotReminders(UUID garageId, ImportPlan plan) {
        AutomationSettings settings = automationSettingsRepository.findByGarageId(garageId)
                .orElseGet(() -> AutomationSettings.builder().build());
        if (!settings.isMotReminderEnabled()) return 0;
        LocalDate today = WorkshopClock.now().toLocalDate();
        LocalDate limit = today.plusDays(settings.getMotReminderDaysBefore());
        return (int) people(plan).filter(p -> p.client.getEmail() != null && !p.client.getEmail().isBlank() && !p.client.isEmailOptOut())
                .flatMap(p -> p.newVehicles.stream())
                .map(Vehicle::getNextMotDate)
                .filter(d -> d != null && !d.isBefore(today) && !d.isAfter(limit))
                .count();
    }

    private static ClientImportPreviewResponse.Example example(ImportPlan.Person person) {
        Client client = person.client;
        String address = Stream.of(client.getAddressLine1(), client.getZipCode(), client.getCity())
                .filter(Objects::nonNull).collect(Collectors.joining(" "));
        return new ClientImportPreviewResponse.Example(person.label(), client.getPhone(), client.getEmail(),
                address.isEmpty() ? null : address, person.newVehicles.stream().map(Vehicle::getDisplayLabel).toList());
    }

    private static List<ImportField> parseFields(String fields) {
        if (fields == null) return null;
        List<ImportField> parsed = new ArrayList<>();
        for (String field : fields.split(",", -1)) {
            try {
                parsed.add(field.isBlank() ? null : ImportField.valueOf(field.strip()));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Contenu de colonne inconnu.");
            }
        }
        return parsed;
    }

    private Garage garage(UUID garageId) {
        return garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
    }

    private void audit(UUID garageId, String action, ClientImport record, String summary) {
        auditLogService.logCurrentUser(garageId, action, AuditAction.ENTITY_CLIENT, record.getId().toString(),
                summary + " — garage=" + garageId);
    }
}
