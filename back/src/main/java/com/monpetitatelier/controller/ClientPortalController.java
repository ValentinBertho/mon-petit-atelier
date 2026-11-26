package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AppointmentMessageRequest;
import com.monpetitatelier.dto.request.ClientBookingRequest;
import com.monpetitatelier.dto.request.StatusUpdateRequest;
import com.monpetitatelier.dto.response.AppointmentMessageResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.*;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.util.AuditAction;
import com.monpetitatelier.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/client-portal")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('CLIENT')")
@Transactional(readOnly = true)
public class ClientPortalController {

    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final GarageRepository garageRepository;
    private final AppointmentMessageRepository appointmentMessageRepository;
    private final com.monpetitatelier.repository.InspectionReportRepository inspectionReportRepository;
    private final VehicleReceptionRepository vehicleReceptionRepository;
    private final VehicleReceptionService vehicleReceptionService;
    private final AppointmentMessageService messageService;
    private final PdfGeneratorService pdfGeneratorService;
    private final PasswordEncoder passwordEncoder;
    private final GdprService gdprService;
    // Booking dependencies
    private final GarageManagementService garageManagementService;
    private final AppointmentService appointmentService;
    private final VehicleService vehicleService;
    private final EmailService emailService;
    private final QuoteService quoteService;
    private final com.monpetitatelier.service.AuditLogService auditLogService;
    private final NotificationTriggerService notificationTriggerService;
    private final AutomationSettingsService automationSettingsService;
    private final com.monpetitatelier.service.VehicleHealthService vehicleHealthService;

    // GET /client-portal/profile - Get client profile
    @GetMapping("/profile")
    public ResponseEntity<Map<String, Object>> getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        Client client = me.main();
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", client.getId());
        profile.put("firstName", client.getFirstName());
        profile.put("lastName", client.getLastName());
        profile.put("email", client.getEmail());
        profile.put("phone", client.getPhone());
        profile.put("addressLine1", client.getAddressLine1());
        profile.put("zipCode", client.getZipCode());
        profile.put("city", client.getCity());

        // Include garages info (multi-garage support)
        List<Map<String, Object>> garages = me.garages().stream().map(g -> {
            Map<String, Object> garage = new LinkedHashMap<>();
            garage.put("id", g.getId());
            garage.put("name", g.getName());
            garage.put("phone", g.getPhone());
            garage.put("email", g.getEmail());
            garage.put("address", g.getAddressLine1());
            garage.put("city", g.getCity());
            garage.put("garageType", g.getGarageType().name());
            garage.put("slug", g.getSlug());
            return garage;
        }).collect(Collectors.toList());
        profile.put("garages", garages);
        return ResponseEntity.ok(profile);
    }

    // PUT /client-portal/profile - Update profile (phone, address)
    @PutMapping("/profile")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                              @RequestBody Map<String, String> updates) {
        PortalClient me = getPortalClient(principal);
        // La personne met à jour ses propres coordonnées : chacun de ses ateliers les reçoit.
        for (Client client : me.records()) {
            if (updates.containsKey("phone")) client.setPhone(updates.get("phone"));
            if (updates.containsKey("addressLine1")) client.setAddressLine1(updates.get("addressLine1"));
            if (updates.containsKey("zipCode")) client.setZipCode(updates.get("zipCode"));
            if (updates.containsKey("city")) client.setCity(updates.get("city"));
            clientRepository.save(client);
        }
        // Return same format as getProfile
        return getProfile(principal);
    }

    // POST /client-portal/profile/change-password - Change password
    @PostMapping("/profile/change-password")
    @Transactional
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                                               @RequestBody Map<String, String> request) {
        PortalClient me = getPortalClient(principal);
        User user = me.main().getUser();

        String currentPassword = request.get("currentPassword");
        String newPassword = request.get("newPassword");

        if (currentPassword == null || newPassword == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Mot de passe actuel et nouveau mot de passe requis"));
        }

        // Verify current password
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Mot de passe actuel incorrect"));
        }

        // Validate new password
        if (newPassword.length() < 6) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Le nouveau mot de passe doit contenir au moins 6 caractères"));
        }

        // Update password
        user.setPassword(passwordEncoder.encode(newPassword));
        return ResponseEntity.ok(Map.of("message", "Mot de passe modifié avec succès"));
    }

    // GET /client-portal/vehicles
    @GetMapping("/vehicles")
    public ResponseEntity<List<Map<String, Object>>> getVehicles(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        List<Vehicle> vehicles = vehicleRepository.findByClientIdIn(me.ids());
        List<Map<String, Object>> result = vehicles.stream()
                .filter(v -> !v.isArchived())
                .map(v -> {
                    Map<String, Object> map = buildVehicleMap(v);
                    map.put("healthFindings", buildHealthFindings(v));
                    return map;
                })
                .collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    // POST /client-portal/vehicles - Create a new vehicle for the client
    @PostMapping("/vehicles")
    @Transactional
    public ResponseEntity<Map<String, Object>> createVehicle(@AuthenticationPrincipal UserPrincipal principal,
                                                              @RequestBody Map<String, Object> request) {
        PortalClient me = getPortalClient(principal);
        // Le véhicule rejoint la fiche d'un atelier de la personne : celui demandé, sinon le premier.
        Object requestedGarage = request.get("garageId");
        Client client = requestedGarage != null
                ? me.inGarage(UUID.fromString(requestedGarage.toString()))
                        .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", requestedGarage))
                : me.main();
        Garage garage = client.getGarages().stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "client", client.getId()));

        Vehicle vehicle = new Vehicle();
        vehicle.setClient(client);
        vehicle.setGarage(garage);
        applyVehicleFields(vehicle, request);

        Vehicle saved = vehicleRepository.save(vehicle);
        return ResponseEntity.status(HttpStatus.CREATED).body(buildVehicleMap(saved));
    }

    // PUT /client-portal/vehicles/{id} - Update a vehicle owned by the client
    @PutMapping("/vehicles/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateVehicle(@AuthenticationPrincipal UserPrincipal principal,
                                                              @PathVariable UUID id,
                                                              @RequestBody Map<String, Object> request) {
        PortalClient me = getPortalClient(principal);
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));

        if (!me.owns(vehicle.getClient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Vous n'êtes pas autorisé à modifier ce véhicule"));
        }

        applyVehicleFields(vehicle, request);
        Vehicle saved = vehicleRepository.save(vehicle);
        return ResponseEntity.ok(buildVehicleMap(saved));
    }

    private void applyVehicleFields(Vehicle vehicle, Map<String, Object> request) {
        if (request.containsKey("registrationNumber")) vehicle.setRegistrationNumber((String) request.get("registrationNumber"));
        if (request.containsKey("serialNumber")) vehicle.setSerialNumber((String) request.get("serialNumber"));
        if (request.containsKey("brand")) vehicle.setBrand((String) request.get("brand"));
        if (request.containsKey("model")) vehicle.setModel((String) request.get("model"));
        if (request.containsKey("year") && request.get("year") != null) vehicle.setYear(((Number) request.get("year")).intValue());
        if (request.containsKey("fuelType")) vehicle.setFuelType((String) request.get("fuelType"));
        if (request.containsKey("mileage") && request.get("mileage") != null) vehicle.setMileage(((Number) request.get("mileage")).intValue());
        if (request.containsKey("vin")) vehicle.setVin((String) request.get("vin"));
        if (request.containsKey("vehicleType") && request.get("vehicleType") != null) {
            try { vehicle.setVehicleType(com.monpetitatelier.entity.enums.VehicleType.valueOf((String) request.get("vehicleType"))); } catch (IllegalArgumentException ignored) {}
        }
        // Un atelier vélo ne reçoit que des vélos, un atelier auto que des autos.
        vehicle.setVehicleType(VehicleService.resolveVehicleType(vehicle.getGarage(), vehicle.getVehicleType()));
        if (request.containsKey("bikeType")) {
            vehicle.setBikeType(com.monpetitatelier.entity.enums.BikeType.parse((String) request.get("bikeType")));
        }
        if (!vehicle.isCycle()) {
            vehicle.setBikeType(null);
        }
        if (request.containsKey("nextMotDate") && request.get("nextMotDate") != null && !((String) request.get("nextMotDate")).isBlank())
            vehicle.setNextMotDate(LocalDate.parse((String) request.get("nextMotDate")));
        if (request.containsKey("nextServiceDate") && request.get("nextServiceDate") != null && !((String) request.get("nextServiceDate")).isBlank())
            vehicle.setNextServiceDate(LocalDate.parse((String) request.get("nextServiceDate")));
    }

    /** Points d'inspection à suivre, tels que l'atelier les a déjà communiqués au client. */
    private List<Map<String, Object>> buildHealthFindings(Vehicle v) {
        return vehicleHealthService.getFindingsSharedWithClient(v.getGarage().getId(), v.getId()).stream()
                .map(f -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("category", f.category());
                    m.put("label", f.label());
                    m.put("status", f.status());
                    m.put("notes", f.notes());
                    m.put("since", f.since());
                    m.put("repairOrderId", f.repairOrderId());
                    return m;
                }).collect(Collectors.toList());
    }

    private Map<String, Object> buildVehicleMap(Vehicle v) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", v.getId());
        map.put("vehicleType", v.getVehicleType() != null ? v.getVehicleType().name() : "AUTO");
        map.put("registrationNumber", v.getRegistrationNumber());
        map.put("serialNumber", v.getSerialNumber());
        map.put("bikeType", v.getBikeType() != null ? v.getBikeType().name() : null);
        map.put("displayLabel", v.getDisplayLabel());
        map.put("brand", v.getBrand());
        map.put("model", v.getModel());
        map.put("year", v.getYear());
        map.put("fuelType", v.getFuelType());
        map.put("mileage", v.getMileage());
        // Les notes du véhicule sont celles de l'atelier : jamais montrées ni modifiées par le client.
        map.put("nextMotDate", v.getNextMotDate());
        map.put("nextServiceDate", v.getNextServiceDate());
        return map;
    }

    // PATCH /client-portal/vehicles/{id}/archive - Archive vehicle (soft delete by client)
    @PatchMapping("/vehicles/{id}/archive")
    @Transactional
    public ResponseEntity<Map<String, String>> archiveVehicle(@AuthenticationPrincipal UserPrincipal principal,
                                                               @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.monpetitatelier.exception.ResourceNotFoundException("Vehicle", "id", id));

        if (!me.owns(vehicle.getClient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Vous n'êtes pas autorisé à modifier ce véhicule"));
        }

        vehicle.setArchived(true);
        vehicle.setArchivedAt(java.time.LocalDateTime.now());
        vehicleRepository.save(vehicle);
        return ResponseEntity.ok(Map.of("message", "Véhicule archivé avec succès"));
    }

    // DELETE /client-portal/vehicles/{id} - Permanently delete a vehicle (GDPR — client only)
    @DeleteMapping("/vehicles/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteVehicle(@AuthenticationPrincipal UserPrincipal principal,
                                                              @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new com.monpetitatelier.exception.ResourceNotFoundException("Vehicle", "id", id));

        if (!me.owns(vehicle.getClient())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Vous n'êtes pas autorisé à supprimer ce véhicule"));
        }

        vehicleRepository.delete(vehicle);
        return ResponseEntity.ok(Map.of("message", "Véhicule supprimé définitivement"));
    }

    // GET /client-portal/appointments
    @GetMapping("/appointments")
    public ResponseEntity<List<Map<String, Object>>> getAppointments(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        List<Appointment> appointments = appointmentRepository.findByClientIdInWithDetails(
                me.ids(), org.springframework.data.domain.PageRequest.of(0, 100));
        List<Map<String, Object>> result = appointments.stream()
                .map(a -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", a.getId());
                    map.put("startTime", a.getStartTime());
                    map.put("endTime", a.getEndTime());
                    map.put("status", a.getStatus().name());
                    map.put("notes", a.getNotes());
                    map.put("clientNotes", a.getClientNotes());
                    if (a.getService() != null) {
                        map.put("serviceName", a.getService().getName());
                        map.put("servicePrice", a.getService().getEstimatedPrice());
                    }
                    if (a.getVehicle() != null) {
                        map.put("vehicleInfo", a.getVehicle().getDisplayLabel());
                    }
                    map.put("garageName", a.getGarage() != null ? a.getGarage().getName() : null);
                    return map;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    // GET /client-portal/repair-orders
    @GetMapping("/repair-orders")
    public ResponseEntity<List<Map<String, Object>>> getRepairOrders(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        List<RepairOrder> orders = repairOrderRepository.findByClientIdIn(me.ids());
        List<Map<String, Object>> result = orders.stream()
                .sorted(Comparator.comparing(RepairOrder::getCreatedAt).reversed())
                .map(ro -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", ro.getId());
                    map.put("orderNumber", ro.getOrderNumber());
                    map.put("status", ro.getStatus().name());
                    map.put("description", ro.getDescription());
                    map.put("totalAmount", ro.getTotalAmount());
                    map.put("createdAt", ro.getCreatedAt());
                    if (ro.getVehicle() != null) {
                        map.put("vehicleInfo", ro.getVehicle().getDisplayLabel());
                    }
                    return map;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    // GET /client-portal/quotes
    @GetMapping("/quotes")
    public ResponseEntity<List<Map<String, Object>>> getQuotes(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        List<Quote> quotes = quoteRepository.findByClientIdIn(me.ids());
        List<Map<String, Object>> result = quotes.stream()
                .filter(ClientPortalController::visibleToClient)
                .sorted(Comparator.comparing(Quote::getCreatedAt).reversed())
                .map(q -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", q.getId());
                    map.put("quoteNumber", q.getQuoteNumber());
                    map.put("status", q.getStatus().name());
                    // Sa propre demande, pas encore chiffrée par l'atelier : « Demande envoyée ».
                    map.put("requestPending", q.getStatus() == QuoteStatus.DRAFT && q.isRequestedByClient());
                    map.put("clientRequestMessage", q.getClientRequestMessage());
                    map.put("validUntil", q.getValidUntil());
                    map.put("totalHt", q.getTotalHt());
                    map.put("totalTtc", q.getTotalTtc());
                    map.put("notes", q.getNotes());
                    map.put("createdAt", q.getCreatedAt());
                    if (q.getVehicle() != null) {
                        map.put("vehicleInfo", q.getVehicle().getBrand() + " " + q.getVehicle().getModel());
                    }
                    return map;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    // GET /client-portal/invoices
    @GetMapping("/invoices")
    public ResponseEntity<List<Map<String, Object>>> getInvoices(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        List<Invoice> invoices = invoiceRepository.findByClientIdIn(me.ids());
        List<Map<String, Object>> result = invoices.stream()
                .filter(inv -> inv.getStatus() != InvoiceStatus.DRAFT && inv.getStatus() != InvoiceStatus.CANCELLED)
                .sorted(Comparator.comparing(Invoice::getCreatedAt).reversed())
                .map(inv -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", inv.getId());
                    map.put("invoiceNumber", inv.getInvoiceNumber());
                    map.put("type", inv.getType() != null ? inv.getType().name() : InvoiceType.INVOICE.name());
                    map.put("status", inv.getStatus().name());
                    map.put("issueDate", inv.getIssueDate());
                    map.put("dueDate", inv.getDueDate());
                    map.put("totalHt", inv.getTotalHt());
                    map.put("totalTtc", inv.getTotalTtc());
                    map.put("notes", inv.getNotes());
                    map.put("creditNoteForInvoiceId", inv.getCreditNoteForInvoice() != null ? inv.getCreditNoteForInvoice().getId() : null);
                    map.put("creditNoteForInvoiceNumber", inv.getCreditNoteForInvoice() != null ? inv.getCreditNoteForInvoice().getInvoiceNumber() : null);
                    map.put("createdAt", inv.getCreatedAt());
                    return map;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    // GET /client-portal/dashboard - Summary data
    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);

        List<Vehicle> vehicles = vehicleRepository.findByClientIdIn(me.ids());
        List<Appointment> appointments = appointmentRepository.findByClientIdInWithDetails(
                me.ids(), org.springframework.data.domain.PageRequest.of(0, 200));
        List<RepairOrder> orders = repairOrderRepository.findByClientIdIn(me.ids());
        List<Invoice> invoices = invoiceRepository.findByClientIdIn(me.ids());
        List<VehicleReception> receptions = vehicleReceptionRepository.findByClientIdIn(me.ids());

        // Upcoming appointments
        List<Map<String, Object>> upcomingAppointments = appointments.stream()
                .filter(a -> a.getStartTime().isAfter(LocalDateTime.now()))
                .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.PENDING)
                .sorted(Comparator.comparing(Appointment::getStartTime))
                .limit(5)
                .map(a -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", a.getId());
                    map.put("startTime", a.getStartTime());
                    map.put("status", a.getStatus().name());
                    map.put("serviceName", a.getService() != null ? a.getService().getName() : null);
                    map.put("vehicleInfo", a.getVehicle() != null ? a.getVehicle().getBrand() + " " + a.getVehicle().getModel() : null);
                    return map;
                }).collect(Collectors.toList());

        // Active repair orders
        List<Map<String, Object>> activeOrders = orders.stream()
                .filter(ro -> ro.getStatus() == RepairOrderStatus.IN_PROGRESS || ro.getStatus() == RepairOrderStatus.WAITING_PARTS)
                .map(ro -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", ro.getId());
                    map.put("orderNumber", ro.getOrderNumber());
                    map.put("status", ro.getStatus().name());
                    map.put("description", ro.getDescription());
                    map.put("vehicleInfo", ro.getVehicle() != null ? ro.getVehicle().getBrand() + " " + ro.getVehicle().getModel() : null);
                    return map;
                }).collect(Collectors.toList());

        // Unpaid invoices
        List<Map<String, Object>> unpaidInvoices = invoices.stream()
                .filter(inv -> inv.getStatus() == InvoiceStatus.ISSUED || inv.getStatus() == InvoiceStatus.OVERDUE)
                .map(inv -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", inv.getId());
                    map.put("invoiceNumber", inv.getInvoiceNumber());
                    map.put("status", inv.getStatus().name());
                    map.put("totalTtc", inv.getTotalTtc());
                    map.put("dueDate", inv.getDueDate());
                    return map;
                }).collect(Collectors.toList());

        Map<String, Object> dashboard = new LinkedHashMap<>();
        dashboard.put("vehicleCount", vehicles.size());
        dashboard.put("appointmentCount", appointments.size());
        dashboard.put("repairOrderCount", orders.size());
        dashboard.put("invoiceCount", invoices.size());
        dashboard.put("receptionCount", receptions.size());
        dashboard.put("upcomingAppointments", upcomingAppointments);
        dashboard.put("activeRepairOrders", activeOrders);
        dashboard.put("unpaidInvoices", unpaidInvoices);

        // Garages info (multi-garage support)
        List<Map<String, Object>> garages = me.garages().stream().map(g -> {
            Map<String, Object> garage = new LinkedHashMap<>();
            garage.put("id", g.getId());
            garage.put("name", g.getName());
            garage.put("slug", g.getSlug());
            garage.put("phone", g.getPhone());
            garage.put("garageType", g.getGarageType().name());
            return garage;
        }).collect(Collectors.toList());
        dashboard.put("garages", garages);

        return ResponseEntity.ok(dashboard);
    }

    // GET /client-portal/quotes/{id} - Get quote detail
    @GetMapping("/quotes/{id}")
    public ResponseEntity<Map<String, Object>> getQuote(@AuthenticationPrincipal UserPrincipal principal,
                                                        @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Quote quote = quoteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", "id", id));

        // Verify this quote belongs to the client (un brouillon n'existe pas encore pour lui)
        if (!me.owns(quote.getClient()) || !visibleToClient(quote)) {
            throw new ResourceNotFoundException("Quote", "id", id);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", quote.getId());
        map.put("quoteNumber", quote.getQuoteNumber());
        map.put("status", quote.getStatus().name());
        map.put("validUntil", quote.getValidUntil());
        map.put("totalHt", quote.getTotalHt());
        map.put("totalTtc", quote.getTotalTtc());
        map.put("notes", quote.getNotes());
        map.put("requestPending", quote.getStatus() == QuoteStatus.DRAFT && quote.isRequestedByClient());
        map.put("clientRequestMessage", quote.getClientRequestMessage());
        map.put("createdAt", quote.getCreatedAt());

        if (quote.getVehicle() != null) {
            map.put("vehicleInfo", quote.getVehicle().getDisplayLabel());
            map.put("bike", quote.getVehicle().isCycle());
        }

        if (quote.getGarage() != null) {
            map.put("garageName", quote.getGarage().getName());
        }

        // Include lines
        if (quote.getLines() != null) {
            List<Map<String, Object>> lines = quote.getLines().stream().map(line -> {
                Map<String, Object> lineMap = new LinkedHashMap<>();
                lineMap.put("id", line.getId());
                lineMap.put("description", line.getDescription());
                lineMap.put("quantity", line.getQuantity());
                lineMap.put("unitPriceHt", line.getUnitPriceHt());
                lineMap.put("totalHt", line.getTotalHt());
                lineMap.put("vatRate", line.getTvaRate());
                return lineMap;
            }).collect(Collectors.toList());
            map.put("lines", lines);
        }

        return ResponseEntity.ok(map);
    }

    // GET /client-portal/invoices/{id} - Get invoice detail
    @GetMapping("/invoices/{id}")
    public ResponseEntity<Map<String, Object>> getInvoice(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));

        // Verify this invoice belongs to the client (un brouillon n'est pas encore émis)
        if (!me.owns(invoice.getClient()) || invoice.getStatus() == InvoiceStatus.DRAFT) {
            throw new ResourceNotFoundException("Invoice", "id", id);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", invoice.getId());
        map.put("invoiceNumber", invoice.getInvoiceNumber());
        map.put("status", invoice.getStatus().name());
        map.put("issueDate", invoice.getIssueDate());
        map.put("dueDate", invoice.getDueDate());
        map.put("totalHt", invoice.getTotalHt());
        map.put("totalTva", invoice.getTotalTva());
        map.put("totalTtc", invoice.getTotalTtc());
        map.put("notes", invoice.getNotes());
        map.put("createdAt", invoice.getCreatedAt());

        if (invoice.getGarage() != null) {
            map.put("garageName", invoice.getGarage().getName());
        }

        // Include lines
        if (invoice.getLines() != null) {
            List<Map<String, Object>> lines = invoice.getLines().stream().map(line -> {
                Map<String, Object> lineMap = new LinkedHashMap<>();
                lineMap.put("id", line.getId());
                lineMap.put("description", line.getDescription());
                lineMap.put("quantity", line.getQuantity());
                lineMap.put("unitPriceHt", line.getUnitPriceHt());
                lineMap.put("totalHt", line.getTotalHt());
                lineMap.put("vatRate", line.getTvaRate());
                return lineMap;
            }).collect(Collectors.toList());
            map.put("lines", lines);
        }

        return ResponseEntity.ok(map);
    }

    // GET /client-portal/repair-orders/{id} - Get repair order detail
    @GetMapping("/repair-orders/{id}")
    public ResponseEntity<Map<String, Object>> getRepairOrder(@AuthenticationPrincipal UserPrincipal principal,
                                                              @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        RepairOrder order = repairOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", id));

        // Verify this order belongs to the client
        if (!me.owns(order.getClient())) {
            throw new ResourceNotFoundException("RepairOrder", "id", id);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", order.getId());
        map.put("orderNumber", order.getOrderNumber());
        map.put("status", order.getStatus().name());
        // Le client voit quand la pièce est prévue, pas la référence ni le fournisseur.
        if (order.getStatus() == com.monpetitatelier.entity.enums.RepairOrderStatus.WAITING_PARTS) {
            map.put("partExpectedDate", order.getPartExpectedDate());
        }
        map.put("description", order.getDescription());
        // order.getNotes() = notes internes de l'atelier, jamais envoyées au client.
        map.put("totalAmount", order.getTotalAmount());
        map.put("createdAt", order.getCreatedAt());

        if (order.getVehicle() != null) {
            map.put("vehicleInfo", order.getVehicle().getDisplayLabel());
        }

        if (order.getGarage() != null) {
            map.put("garageName", order.getGarage().getName());
        }

        // Include lines
        if (order.getLines() != null) {
            List<Map<String, Object>> lines = order.getLines().stream().map(line -> {
                Map<String, Object> lineMap = new LinkedHashMap<>();
                lineMap.put("id", line.getId());
                lineMap.put("description", line.getDescription());
                lineMap.put("quantity", line.getQuantity());
                lineMap.put("unitPrice", line.getUnitPrice());
                lineMap.put("totalPrice", line.getTotalPrice());
                lineMap.put("lineType", line.getLineType());
                return lineMap;
            }).collect(Collectors.toList());
            map.put("lines", lines);
        }

        return ResponseEntity.ok(map);
    }

    // GET /client-portal/repair-orders/{id}/inspection-report - Get inspection report (only if sent)
    @GetMapping("/repair-orders/{id}/inspection-report")
    public ResponseEntity<Map<String, Object>> getInspectionReport(@AuthenticationPrincipal UserPrincipal principal,
                                                                    @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        RepairOrder order = repairOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", id));
        if (!me.owns(order.getClient()))
            throw new ResourceNotFoundException("RepairOrder", "id", id);

        return inspectionReportRepository.findByRepairOrderId(id)
                .filter(r -> r.getSentAt() != null)
                .map(r -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", r.getId());
                    map.put("sentAt", r.getSentAt());
                    map.put("notes", r.getNotes());
                    List<Map<String, Object>> items = r.getItems().stream()
                            .sorted(java.util.Comparator.comparingInt(
                                    com.monpetitatelier.entity.InspectionReportItem::getSortOrder))
                            .map(item -> {
                                Map<String, Object> m = new LinkedHashMap<>();
                                m.put("category", item.getCategory().name());
                                m.put("label", item.getLabel());
                                m.put("status", item.getStatus().name());
                                m.put("notes", item.getNotes());
                                return m;
                            }).collect(Collectors.toList());
                    map.put("items", items);
                    return ResponseEntity.ok(map);
                })
                // Pas de rapport envoyé : réponse vide plutôt qu'un 404 (cas normal, pas une erreur).
                .orElse(ResponseEntity.noContent().build());
    }

    // GET /client-portal/repair-orders/{id}/inspection-report/pdf
    @GetMapping("/repair-orders/{id}/inspection-report/pdf")
    public ResponseEntity<byte[]> getInspectionReportPdf(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        RepairOrder order = repairOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", id));
        if (!me.owns(order.getClient()))
            throw new ResourceNotFoundException("RepairOrder", "id", id);

        return inspectionReportRepository.findByRepairOrderId(id)
                .filter(r -> r.getSentAt() != null)
                .map(report -> {
                    byte[] pdf = pdfGeneratorService.generateInspectionReportPdf(report);
                    return ResponseEntity.ok()
                            .header("Content-Type", "application/pdf")
                            .header("Content-Disposition", "inline; filename=\"rapport-inspection.pdf\"")
                            .body(pdf);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // PATCH /client-portal/quotes/{id}/status - Accept or refuse a quote (with optional signature)
    @PatchMapping("/quotes/{id}/status")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateQuoteStatus(@AuthenticationPrincipal UserPrincipal principal,
                                                                  @PathVariable UUID id,
                                                                  @RequestParam String status,
                                                                  @RequestBody(required = false) StatusUpdateRequest request,
                                                                  HttpServletRequest httpRequest) {
        PortalClient me = getPortalClient(principal);
        Quote quote = quoteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", "id", id));

        // Verify this quote belongs to the client (un brouillon n'existe pas encore pour lui)
        if (!me.owns(quote.getClient()) || !visibleToClient(quote)) {
            throw new ResourceNotFoundException("Quote", "id", id);
        }

        // Only allow ACCEPTED or REFUSED status changes for clients
        if (!"ACCEPTED".equals(status) && !"REFUSED".equals(status)) {
            return ResponseEntity.badRequest().build();
        }

        // Le client ne répond qu'à un devis en attente de sa réponse : pas à un brouillon, ni à un
        // devis annulé, expiré ou remplacé par une révision.
        if (quote.getStatus() != QuoteStatus.SENT) {
            throw new com.monpetitatelier.exception.ConflictException("Ce devis n'attend plus de réponse");
        }

        // Signature et preuve d'acceptation. Ce chemin — le portail — est le plus emprunté par les
        // clients ; il n'enregistrait ni l'horodatage ni l'IP, contrairement au parcours magic-link
        // (QuoteController), ce qui affaiblissait la valeur probante des devis signés en ligne.
        if ("ACCEPTED".equals(status)) {
            if (request != null && request.getClientSignatureDataUrl() != null
                    && !request.getClientSignatureDataUrl().isBlank()) {
                quote.setClientSignatureUrl(request.getClientSignatureDataUrl());
            }
            String forwarded = httpRequest.getHeader("X-Forwarded-For");
            quote.setSignatureIp((forwarded != null && !forwarded.isBlank())
                    ? forwarded.split(",")[0].trim()
                    : httpRequest.getRemoteAddr());
            quote.setSignatureUserAgent(httpRequest.getHeader("User-Agent"));
            quote.setSignedAt(java.time.LocalDateTime.now());
        }

        if ("REFUSED".equals(status) && request != null && request.getRefusalReason() != null
                && !request.getRefusalReason().isBlank()) {
            String reason = request.getRefusalReason().strip();
            quote.setRefusalReason(reason.length() > 500 ? reason.substring(0, 500) : reason);
        }

        QuoteStatus previous = quote.getStatus();
        quote.setStatus(QuoteStatus.valueOf(status));
        if ("ACCEPTED".equals(status)) {
            // Devis complémentaire : ses lignes rejoignent l'OR en cours, sinon elles ne seraient
            // jamais facturées.
            quoteService.addAcceptedLinesToOrder(quote);
        }
        quoteRepository.save(quote);
        // Ce chemin n'appelle pas QuoteService : l'entrée d'audit se pose ici, sinon une
        // acceptation depuis le portail — la plus fréquente — n'apparaîtrait pas au journal.
        auditLogService.logCurrentUser(quote.getGarage() != null ? quote.getGarage().getId() : null,
                AuditAction.forQuoteStatus(quote.getStatus()),
                AuditAction.ENTITY_QUOTE, quote.getId().toString(),
                String.format("Devis %s : %s → %s (%s € TTC) depuis le portail client — garage=%s",
                        quote.getQuoteNumber(), previous, quote.getStatus(), quote.getTotalTtc(),
                        quote.getGarage() != null ? quote.getGarage().getId() : null));

        // L'atelier est prévenu de la réponse, acceptation comme refus (le refus n'était signalé à
        // personne quand il venait de l'espace client).
        try {
            if ("ACCEPTED".equals(status)) {
                notificationTriggerService.notifyGarageQuoteAccepted(quote);
            } else {
                notificationTriggerService.notifyQuoteRefused(quote);
            }
        } catch (Exception e) { log.warn("[PORTAIL] Notification garage (réponse au devis) en échec: {}", e.getMessage()); }

        return getQuote(principal, id);
    }

    // GET /client-portal/garages/search
    // Seuls les ateliers qui ont accepté d'apparaître dans l'annuaire, actifs et qui prennent des
    // rendez-vous en ligne. Avant, tous les ateliers actifs étaient listés sans leur accord.
    @GetMapping("/garages/search")
    public ResponseEntity<List<Map<String, Object>>> searchGarages(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String garageType) {

        String pattern = query == null || query.isBlank()
                ? "%"
                : "%" + escapeLike(query.trim().toLowerCase(java.util.Locale.ROOT)) + "%";
        String exactCity = city == null ? "" : city.trim().toLowerCase(java.util.Locale.ROOT);
        com.monpetitatelier.entity.enums.GarageType type = parseGarageType(garageType);

        List<Garage> garages = garageRepository.searchDirectory(
                pattern, exactCity, type == null, type != null ? type : com.monpetitatelier.entity.enums.GarageType.AUTO);

        List<Map<String, Object>> result = garages.stream().map(g -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", g.getId());
            map.put("name", g.getName());
            map.put("slug", g.getSlug());
            map.put("phone", g.getPhone());
            map.put("email", g.getEmail());
            map.put("addressLine1", g.getAddressLine1());
            map.put("city", g.getCity());
            map.put("zipCode", g.getZipCode());
            map.put("description", g.getDescription());
            map.put("garageType", g.getGarageType().name());
            map.put("logoUrl", g.getLogoUrl());
            return map;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(result);
    }

    // Message endpoints for appointments
    @GetMapping("/appointments/{appointmentId}")
    public ResponseEntity<Map<String, Object>> getAppointment(@AuthenticationPrincipal UserPrincipal principal,
                                                               @PathVariable UUID appointmentId) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        // Verify this appointment belongs to the client
        if (!me.owns(appointment.getClient())) {
            throw new ResourceNotFoundException("Appointment", "id", appointmentId);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", appointment.getId());
        map.put("startTime", appointment.getStartTime());
        map.put("endTime", appointment.getEndTime());
        map.put("status", appointment.getStatus().name());
        map.put("notes", appointment.getNotes());
        map.put("clientNotes", appointment.getClientNotes());
        map.put("appointmentDate", appointment.getStartTime().toLocalDate());
        if (appointment.getService() != null) {
            map.put("serviceName", appointment.getService().getName());
            map.put("servicePrice", appointment.getService().getEstimatedPrice());
            map.put("serviceId", appointment.getService().getId());
        }
        if (appointment.getVehicle() != null) {
            map.put("vehicleInfo", appointment.getVehicle().getDisplayLabel());
        }
        map.put("garageName", appointment.getGarage() != null ? appointment.getGarage().getName() : null);
        // Pour « Déplacer » : les créneaux libres se lisent sur la page publique de l'atelier.
        map.put("garageSlug", appointment.getGarage() != null ? appointment.getGarage().getSlug() : null);
        map.put("garagePhone", appointment.getGarage() != null ? appointment.getGarage().getPhone() : null);

        // Include linked repair order if exists
        Optional<RepairOrder> linkedRO = repairOrderRepository.findByAppointmentId(appointment.getId());
        linkedRO.ifPresent(ro -> {
            map.put("linkedRepairOrderId", ro.getId());
            map.put("linkedRepairOrderNumber", ro.getOrderNumber());
        });

        return ResponseEntity.ok(map);
    }

    @GetMapping("/appointments/{appointmentId}/messages")
    public ResponseEntity<List<AppointmentMessageResponse>> getAppointmentMessages(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID appointmentId) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        // Verify this appointment belongs to the client
        if (!me.owns(appointment.getClient())) {
            throw new ResourceNotFoundException("Appointment", "id", appointmentId);
        }

        List<AppointmentMessageResponse> messages = messageService.getMessages(appointmentId);
        return ResponseEntity.ok(messages);
    }

    @PostMapping("/appointments/{appointmentId}/messages")
    @Transactional
    public ResponseEntity<AppointmentMessageResponse> createAppointmentMessage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID appointmentId,
            @Valid @RequestBody AppointmentMessageRequest request) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        // Verify this appointment belongs to the client
        if (!me.owns(appointment.getClient())) {
            throw new ResourceNotFoundException("Appointment", "id", appointmentId);
        }

        AppointmentMessageResponse message = messageService.createMessage(
                appointmentId, request, MessageSender.CLIENT, null);
        // Notify garage staff of new message from client
        try {
            appointmentMessageRepository.findById(message.getId()).ifPresent(
                    msg -> notificationTriggerService.notifyGarageNewMessageFromClient(msg));
        } catch (Exception e) {
            log.warn("[PORTAIL] Notification garage (nouveau message client) en échec: {}", e.getMessage());
        }
        return ResponseEntity.status(201).body(message);
    }

    @PostMapping("/appointments/{appointmentId}/messages/mark-read")
    @Transactional
    public ResponseEntity<Void> markAppointmentMessagesAsRead(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID appointmentId) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        // Verify this appointment belongs to the client
        if (!me.owns(appointment.getClient())) {
            throw new ResourceNotFoundException("Appointment", "id", appointmentId);
        }

        messageService.markAsReadByClient(appointmentId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/quotes/{id}/pdf")
    public ResponseEntity<byte[]> downloadQuotePdf(@AuthenticationPrincipal UserPrincipal principal,
                                                    @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Quote quote = quoteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", "id", id));

        // Verify this quote belongs to the client (un brouillon n'existe pas encore pour lui)
        if (!me.owns(quote.getClient()) || quote.getStatus() == QuoteStatus.DRAFT) {
            throw new ResourceNotFoundException("Quote", "id", id);
        }

        // Use PdfGeneratorService to generate PDF
        byte[] pdfBytes = pdfGeneratorService.generateQuotePdf(quote);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "Devis-" + quote.getQuoteNumber() + ".pdf");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }

    @GetMapping("/invoices/{id}/pdf")
    public ResponseEntity<byte[]> downloadInvoicePdf(@AuthenticationPrincipal UserPrincipal principal,
                                                      @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));

        // Verify this invoice belongs to the client (un brouillon n'est pas encore émis)
        if (!me.owns(invoice.getClient()) || invoice.getStatus() == InvoiceStatus.DRAFT) {
            throw new ResourceNotFoundException("Invoice", "id", id);
        }

        // Use PdfGeneratorService to generate PDF
        byte[] pdfBytes = pdfGeneratorService.generateInvoicePdf(invoice);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "Facture-" + invoice.getInvoiceNumber() + ".pdf");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }

    @GetMapping("/repair-orders/{id}/pdf")
    public ResponseEntity<byte[]> downloadRepairOrderPdf(@AuthenticationPrincipal UserPrincipal principal,
                                                          @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        RepairOrder order = repairOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", id));

        // Verify this order belongs to the client
        if (!me.owns(order.getClient())) {
            throw new ResourceNotFoundException("RepairOrder", "id", id);
        }

        // Use PdfGeneratorService to generate PDF
        byte[] pdfBytes = pdfGeneratorService.generateRepairOrderPdf(order);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "OR-" + order.getOrderNumber() + ".pdf");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }

    // ========== VEHICLE RECEPTIONS (PV de réception) ==========

    @GetMapping("/vehicle-receptions")
    public ResponseEntity<List<com.monpetitatelier.dto.response.VehicleReceptionResponse>> getMyReceptions(
            @AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        return ResponseEntity.ok(vehicleReceptionService.getByClients(me.ids()));
    }

    @GetMapping("/vehicle-receptions/{id}")
    public ResponseEntity<com.monpetitatelier.dto.response.VehicleReceptionResponse> getMyReception(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        VehicleReception reception = vehicleReceptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", id));

        if (!me.owns(reception.getClient())) {
            throw new ResourceNotFoundException("VehicleReception", "id", id);
        }
        return ResponseEntity.ok(vehicleReceptionService.toResponseDto(reception));
    }

    @GetMapping(value = "/vehicle-receptions/{id}/pdf", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadMyReceptionPdf(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        PortalClient me = getPortalClient(principal);
        VehicleReception reception = vehicleReceptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", id));

        if (!me.owns(reception.getClient())) {
            throw new ResourceNotFoundException("VehicleReception", "id", id);
        }

        byte[] pdf = pdfGeneratorService.generateVehicleReceptionPdf(reception);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("inline", "PV-reception.pdf");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // ========== APPOINTMENT RESCHEDULE ==========

    /**
     * POST /client-portal/appointments/{appointmentId}/reschedule  {"startTime": "2026-12-03T09:30:00"}
     * Le client déplace lui-même son rendez-vous sur un créneau libre de la même prestation, avec le
     * même préavis que l'annulation. Le RDV redevient « à confirmer », sauf confirmation d'office.
     */
    @PostMapping("/appointments/{appointmentId}/reschedule")
    @Transactional
    public ResponseEntity<Map<String, Object>> rescheduleAppointment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID appointmentId,
            @RequestBody Map<String, String> body) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .filter(a -> me.owns(a.getClient()))
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        if (appointment.getStatus() != AppointmentStatus.PENDING && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            return ResponseEntity.badRequest().body(Map.of("error", "Ce rendez-vous ne peut plus être déplacé."));
        }
        if (appointment.getService() == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Ce rendez-vous n'a pas de prestation : contactez l'atelier pour le déplacer."));
        }
        Garage garage = appointment.getGarage();
        int noticeHours = automationSettingsService.getForGarageOrDefault(garage.getId()).getClientCancellationNoticeHours();
        if (noticeHours > 0 && java.time.LocalDateTime.now().isAfter(appointment.getStartTime().minusHours(noticeHours))) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Le rendez-vous ne peut plus être déplacé en ligne moins de " + noticeHours + " h avant."
                            + (garage.getPhone() != null ? " Contactez l'atelier au " + garage.getPhone() + "." : "")));
        }

        java.time.LocalDateTime newStart;
        try {
            newStart = java.time.LocalDateTime.parse(body != null ? body.get("startTime") : null);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Créneau invalide."));
        }
        boolean offered = appointmentService
                .getAvailableSlots(garage.getId(), newStart.toLocalDate(), appointment.getService().getId())
                .stream().anyMatch(slot -> slot.startTime().equals(newStart));
        if (!offered || newStart.isBefore(java.time.LocalDateTime.now())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ce créneau n'est plus disponible, veuillez en choisir un autre."));
        }

        java.time.LocalDateTime previousStart = appointment.getStartTime();
        appointment.setStartTime(newStart);
        appointment.setEndTime(newStart.plusMinutes(appointment.getService().getDurationMinutes()));
        appointment.setStatus(automationSettingsService.getForGarageOrDefault(garage.getId()).isBookingAutoConfirm()
                ? AppointmentStatus.CONFIRMED : AppointmentStatus.PENDING);
        Appointment saved = appointmentRepository.save(appointment);
        log.info("[PORTAIL] RDV {} déplacé par le client : {} → {}", saved.getId(), previousStart, newStart);

        try { notificationTriggerService.notifyGarageAppointmentRescheduledByClient(saved, previousStart); }
        catch (Exception e) { log.warn("[PORTAIL] Notification garage (RDV déplacé) en échec: {}", e.getMessage()); }
        if (saved.getClient() != null && saved.getClient().getEmail() != null) {
            try { emailService.sendBookingEmail(saved, null, true); }
            catch (Exception e) { log.warn("[PORTAIL] E-mail RDV déplacé en échec: {}", e.getMessage()); }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", saved.getId());
        response.put("startTime", saved.getStartTime());
        response.put("endTime", saved.getEndTime());
        response.put("status", saved.getStatus().name());
        return ResponseEntity.ok(response);
    }

    // ========== APPOINTMENT CANCELLATION ==========

    /**
     * POST /client-portal/appointments/{appointmentId}/cancel
     * Allows a client to cancel their own appointment.
     * Notifies the garage and optionally suggests new slots.
     */
    @PostMapping("/appointments/{appointmentId}/cancel")
    @Transactional
    public ResponseEntity<Map<String, Object>> cancelAppointment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID appointmentId,
            @RequestBody(required = false) com.monpetitatelier.dto.request.CancelAppointmentRequest request) {
        PortalClient me = getPortalClient(principal);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        if (!me.owns(appointment.getClient())) {
            throw new ResourceNotFoundException("Appointment", "id", appointmentId);
        }

        if (appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.NO_SHOW) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Ce rendez-vous ne peut pas être annulé"));
        }

        // Intervention déjà démarrée : le véhicule est à l'atelier, l'annulation en ligne n'a plus
        // de sens et laisserait le travail engagé rattaché à un rendez-vous annulé.
        if (appointment.getStatus() == AppointmentStatus.IN_PROGRESS) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "L'intervention a déjà commencé. Contactez directement l'atelier."));
        }

        // Préavis minimal paramétré par l'atelier (24 h par défaut).
        int noticeHours = automationSettingsService.getForGarageOrDefault(appointment.getGarage().getId())
                .getClientCancellationNoticeHours();
        if (noticeHours > 0 && appointment.getStartTime() != null
                && java.time.LocalDateTime.now().isAfter(appointment.getStartTime().minusHours(noticeHours))) {
            String phone = appointment.getGarage() != null ? appointment.getGarage().getPhone() : null;
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "L'annulation en ligne n'est plus possible moins de " + noticeHours
                            + " h avant le rendez-vous."
                            + (phone != null ? " Contactez l'atelier au " + phone + "." : "")));
        }

        // Cancel the appointment
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancelledByClient(true);
        if (request != null && request.getReason() != null) {
            appointment.setCancellationReason(request.getReason());
        }
        appointmentRepository.save(appointment);

        Garage garage = appointment.getGarage();
        String appointmentDate = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm"))
                : "-";
        String serviceName = appointment.getService() != null ? appointment.getService().getName() : "Prestation";
        Client client = appointment.getClient();
        String clientName = client.getFirstName() + " " + client.getLastName();

        // Notify garage staff via email + in-app notification
        try { notificationTriggerService.notifyGarageAppointmentCancelledByClient(appointment); }
        catch (Exception e) { log.warn("[PORTAIL] Notification garage (annulation RDV) en échec: {}", e.getMessage()); }
        if (garage != null && garage.getEmail() != null) {
            try {
                emailService.sendAppointmentCancelledByClientEmail(
                        garage.getEmail(), garage.getName(), clientName, appointmentDate, serviceName,
                        request != null ? request.getReason() : null);
            } catch (Exception e) {
                // Non-blocking
            }
        }

        // Suggest new slots to client (if enabled and client has email)
        List<String> suggestedSlots = List.of();
        String bookingUrl = null;
        if (garage != null && client.getEmail() != null) {
            try {
                java.time.LocalDateTime now = java.time.LocalDateTime.now();
                var upcoming = appointmentRepository.findUpcomingByGarage(
                        garage.getId(), now,
                        org.springframework.data.domain.PageRequest.of(0, 5));

                suggestedSlots = upcoming.stream()
                        .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                        .map(a -> a.getStartTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm")))
                        .collect(Collectors.toList());

                bookingUrl = "/booking?garageSlug=" + garage.getSlug();

                if (!suggestedSlots.isEmpty()) {
                    emailService.sendSlotSuggestionsEmail(
                            client.getEmail(),
                            client.getFirstName() != null ? client.getFirstName() : "Client",
                            garage.getName(), suggestedSlots, bookingUrl);
                }
            } catch (Exception e) {
                // Non-blocking
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Rendez-vous annulé avec succès");
        response.put("appointmentId", appointmentId);
        response.put("suggestedSlots", suggestedSlots);
        response.put("bookingUrl", bookingUrl);
        return ResponseEntity.ok(response);
    }

    // ========== GDPR ENDPOINTS ==========

    // GET /client-portal/gdpr/export - Export all personal data (GDPR Article 20)
    @GetMapping("/gdpr/export")
    public ResponseEntity<Map<String, Object>> exportPersonalData(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        // Une entrée par atelier fréquenté : chaque fiche est tenue par un atelier différent.
        List<Map<String, Object>> perGarage = me.records().stream()
                .map(client -> gdprService.exportClientData(client.getId()))
                .collect(Collectors.toList());
        Map<String, Object> data = new LinkedHashMap<>(perGarage.get(0));
        if (perGarage.size() > 1) {
            data.put("garageRecords", perGarage);
        }
        return ResponseEntity.ok(data);
    }

    // POST /client-portal/gdpr/withdraw-consent - Withdraw consent (GDPR Article 7)
    @PostMapping("/gdpr/withdraw-consent")
    @Transactional
    public ResponseEntity<Map<String, String>> withdrawConsent(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        me.records().forEach(client -> gdprService.withdrawConsent(client.getId()));
        return ResponseEntity.ok(Map.of("message", "Consentement retiré avec succès"));
    }

    // DELETE /client-portal/gdpr/delete-account - Right to be forgotten (GDPR Article 17)
    @DeleteMapping("/gdpr/delete-account")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteAccount(@AuthenticationPrincipal UserPrincipal principal,
                                                             @RequestParam(required = false) String confirmEmail) {
        PortalClient me = getPortalClient(principal);
        // Étape de confirmation explicite (action destructive et irréversible) : le client doit
        // re-saisir l'adresse email de son compte. Les comptes portail sont sans mot de passe ;
        // combiné aux liens magiques désormais à usage unique, cela empêche une suppression
        // accidentelle ou déclenchée à partir d'une session non maîtrisée.
        String accountEmail = me.main().getUser() != null ? me.main().getUser().getEmail() : me.main().getEmail();
        if (confirmEmail == null || accountEmail == null
                || !confirmEmail.trim().equalsIgnoreCase(accountEmail.trim())) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Confirmation requise : saisissez l'adresse email de votre compte pour confirmer la suppression."));
        }
        // Le droit à l'oubli vaut auprès de chaque atelier : toutes les fiches de la personne.
        me.records().forEach(client -> gdprService.deleteClientAccount(client.getId()));
        return ResponseEntity.ok(Map.of("message", "Compte supprimé définitivement"));
    }

    // PUT /client-portal/preferences - Update communication preferences & granular consents
    @PutMapping("/preferences")
    @Transactional
    public ResponseEntity<Map<String, Object>> updatePreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody com.monpetitatelier.dto.request.ClientPreferencesRequest request,
            HttpServletRequest httpRequest) {
        PortalClient me = getPortalClient(principal);

        // Capture IP + User-Agent as proof of consent
        String ip = httpRequest.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) ip = httpRequest.getRemoteAddr();
        String ua = httpRequest.getHeader("User-Agent");

        // Les préférences sont celles de la personne : elles valent auprès de chacun de ses ateliers.
        for (Client client : me.records()) {
            if (request.getPreferredCommunicationChannel() != null) {
                client.setPreferredCommunicationChannel(
                        com.monpetitatelier.entity.enums.CommunicationChannel.valueOf(
                                request.getPreferredCommunicationChannel()
                        )
                );
            }
            gdprService.updateGranularConsents(
                    client.getId(),
                    request.getEmailTransactionalConsent(),
                    request.getMarketingConsent(),
                    request.getPushConsent(),
                    request.getSmsConsent(),
                    request.getAnalyticsConsent(),
                    ip, ua
            );
            clientRepository.save(client);
        }
        return ResponseEntity.ok(buildPreferencesMap(me.main()));
    }

    // GET /client-portal/preferences - Get current preferences
    @GetMapping("/preferences")
    public ResponseEntity<Map<String, Object>> getPreferences(@AuthenticationPrincipal UserPrincipal principal) {
        PortalClient me = getPortalClient(principal);
        return ResponseEntity.ok(buildPreferencesMap(me.main()));
    }

    private Map<String, Object> buildPreferencesMap(Client client) {
        Map<String, Object> prefs = new LinkedHashMap<>();
        prefs.put("preferredCommunicationChannel", client.getPreferredCommunicationChannel() != null
                ? client.getPreferredCommunicationChannel().name() : "EMAIL");
        prefs.put("emailTransactionalConsent", client.isEmailTransactionalConsent());
        prefs.put("emailTransactionalConsentDate", client.getEmailTransactionalConsentDate());
        prefs.put("marketingConsent", client.isMarketingConsent());
        prefs.put("marketingConsentDate", client.getMarketingConsentDate());
        prefs.put("pushConsent", client.isPushConsent());
        prefs.put("pushConsentDate", client.getPushConsentDate());
        prefs.put("smsConsent", client.isSmsConsent());
        prefs.put("smsConsentDate", client.getSmsConsentDate());
        prefs.put("analyticsConsent", client.isAnalyticsConsent());
        prefs.put("analyticsConsentDate", client.getAnalyticsConsentDate());
        prefs.put("consentDate", client.getConsentDate());
        prefs.put("consentWithdrawnDate", client.getConsentWithdrawnDate());
        return prefs;
    }

    // ========== AUTHENTICATED BOOKING ==========

    /**
     * POST /client-portal/garages/{slug}/book
     * Book an appointment directly for a logged-in client (no OTP required).
     */
    @PostMapping("/garages/{slug}/book")
    @Transactional
    public ResponseEntity<Map<String, Object>> bookAppointment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String slug,
            @Valid @RequestBody ClientBookingRequest request) {

        PortalClient me = getPortalClient(principal);

        Garage garage = garageRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "slug", slug));

        Client client = clientForGarage(me, garage);

        // Resolve service and compute end time
        GarageService garageService = garageManagementService.getServiceById(request.getServiceId(), garage.getId());
        LocalDateTime endTime = request.getStartTime().plusMinutes(garageService.getDurationMinutes());

        // Check slot availability
        if (!appointmentService.isSlotAvailable(garage.getId(), request.getStartTime(), endTime)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ce créneau n'est plus disponible, veuillez en choisir un autre."));
        }

        // Resolve vehicle
        Vehicle vehicle = resolveVehicle(request, me, client, garage);

        // Create appointment
        Appointment appointment = Appointment.builder()
                .startTime(request.getStartTime())
                .endTime(endTime)
                .status(automationSettingsService.getForGarageOrDefault(garage.getId()).isBookingAutoConfirm()
                        ? AppointmentStatus.CONFIRMED : AppointmentStatus.PENDING)
                .clientNotes(request.getClientNotes())
                .garage(garage)
                .client(client)
                .vehicle(vehicle)
                .service(garageService)
                .build();

        Appointment saved = appointmentService.createAppointment(garage.getId(), appointment);

        // Send confirmation email
        if (client.getEmail() != null && !client.getEmail().isBlank()) {
            try {
                emailService.sendBookingEmail(saved);
            } catch (Exception e) { log.warn("[PORTAIL] Email confirmation RDV en échec: {}", e.getMessage()); }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", saved.getId());
        response.put("startTime", saved.getStartTime());
        response.put("endTime", saved.getEndTime());
        response.put("status", saved.getStatus().name());
        response.put("serviceName", garageService.getName());
        response.put("garageName", garage.getName());
        if (vehicle != null) {
            response.put("registrationNumber", vehicle.getRegistrationNumber());
            response.put("vehicleLabel", vehicle.getDisplayLabel());
            response.put("vehicleBrand", vehicle.getBrand());
            response.put("vehicleModel", vehicle.getModel());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    private Vehicle resolveVehicle(ClientBookingRequest request, PortalClient me, Client client, Garage garage) {
        if (request.getVehicleId() != null) {
            Vehicle owned = vehicleRepository.findById(request.getVehicleId())
                    .filter(v -> me.owns(v.getClient()))
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", request.getVehicleId()));
            if (owned.getGarage().getId().equals(garage.getId())) {
                return owned;
            }
            // Véhicule connu d'un autre atelier de la personne : chaque atelier tient sa propre
            // fiche véhicule, on le déclare donc à celui-ci, sur la fiche client de cet atelier.
            Vehicle copy = Vehicle.builder()
                    .vehicleType(VehicleService.resolveVehicleType(garage, owned.getVehicleType()))
                    .registrationNumber(owned.getRegistrationNumber())
                    .serialNumber(owned.getSerialNumber())
                    .bikeType(owned.getBikeType())
                    .brand(owned.getBrand())
                    .model(owned.getModel())
                    .year(owned.getYear())
                    .fuelType(owned.getFuelType())
                    .client(client)
                    .garage(garage)
                    .build();
            return vehicleService.findExisting(garage.getId(), copy)
                    .filter(v -> v.getClient().getId().equals(client.getId()))
                    .orElseGet(() -> vehicleService.createVehicle(garage.getId(), copy));
        }
        if (garage.getGarageType() == com.monpetitatelier.entity.enums.GarageType.CYCLE) {
            return resolveNewBike(request, client, garage);
        }
        if (request.getRegistrationNumber() != null && !request.getRegistrationNumber().isBlank()) {
            return vehicleService.findByGarageAndPlate(garage.getId(), request.getRegistrationNumber())
                    .filter(v -> v.getClient().getId().equals(client.getId()))
                    .orElseGet(() -> {
                        Vehicle newVehicle = Vehicle.builder()
                                .registrationNumber(request.getRegistrationNumber())
                                .brand(request.getVehicleBrand())
                                .model(request.getVehicleModel())
                                .client(client)
                                .garage(garage)
                                .build();
                        return vehicleService.createVehicle(garage.getId(), newVehicle);
                    });
        }
        return null;
    }

    /**
     * Nouveau vélo saisi pendant une réservation chez un atelier vélo : retrouvé par son numéro de
     * série s'il est déjà sur la fiche de ce client, créé sinon (marque, numéro ou type suffisent).
     */
    private Vehicle resolveNewBike(ClientBookingRequest request, Client client, Garage garage) {
        boolean hasSerial = request.getSerialNumber() != null && !request.getSerialNumber().isBlank();
        boolean hasBrand = request.getVehicleBrand() != null && !request.getVehicleBrand().isBlank();
        com.monpetitatelier.entity.enums.BikeType bikeType =
                com.monpetitatelier.entity.enums.BikeType.parse(request.getBikeType());
        if (!hasSerial && !hasBrand && bikeType == null) {
            return null;
        }
        if (hasSerial) {
            Optional<Vehicle> known = vehicleService.findByGarageAndSerial(garage.getId(), request.getSerialNumber());
            if (known.isPresent()) {
                // Un numéro déjà enregistré pour un autre client n'est pas rattaché à celui-ci.
                return known.get().getClient().getId().equals(client.getId()) ? known.get() : null;
            }
        }
        return vehicleService.createVehicle(garage.getId(), Vehicle.builder()
                .vehicleType(com.monpetitatelier.entity.enums.VehicleType.CYCLE)
                .serialNumber(hasSerial ? request.getSerialNumber().trim() : null)
                .bikeType(bikeType)
                .brand(request.getVehicleBrand())
                .model(request.getVehicleModel())
                .client(client)
                .garage(garage)
                .build());
    }


    // POST /client-portal/quote-requests - Request a quote from client portal
    @PostMapping("/quote-requests")
    @Transactional
    public ResponseEntity<Map<String, Object>> requestQuote(@AuthenticationPrincipal UserPrincipal principal,
                                                            @RequestBody Map<String, String> request) {
        PortalClient me = getPortalClient(principal);

        // Demande adressée à un atelier de la personne, rattachée à sa fiche dans cet atelier.
        String garageIdRaw = request.get("garageId");
        Client client = garageIdRaw != null
                ? me.inGarage(UUID.fromString(garageIdRaw)).orElse(null)
                : me.main();
        if (client == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Garage introuvable"));
        }
        UUID garageId = client.getGarages().iterator().next().getId();
        // Le véhicule doit être celui de la personne dans cet atelier.
        Vehicle vehicle = request.get("vehicleId") != null
                ? vehicleRepository.findById(UUID.fromString(request.get("vehicleId")))
                        .filter(v -> v.getClient().getId().equals(client.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", request.get("vehicleId")))
                : null;

        Quote quote = Quote.builder()
                .client(client)
                .vehicle(vehicle)
                .validUntil(LocalDate.now().plusDays(30))
                .requestedByClient(true)
                .clientRequestMessage(request.get("message") != null && !request.get("message").isBlank()
                        ? request.get("message").strip() : null)
                .totalHt(BigDecimal.ZERO)
                .totalTva(BigDecimal.ZERO)
                .totalTtc(BigDecimal.ZERO)
                .status(QuoteStatus.DRAFT)
                .build();

        Quote saved = quoteService.createQuote(garageId, quote);
        try {
            notificationTriggerService.notifyGarageQuoteRequested(saved);
        } catch (Exception e) { log.warn("[PORTAIL] Notification garage (demande de devis) en échec: {}", e.getMessage()); }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", saved.getId(),
                "quoteNumber", saved.getQuoteNumber(),
                "status", saved.getStatus().name(),
                "message", "Demande de devis envoyée au garage"
        ));
    }

    /** Un devis n'existe pour le client qu'une fois envoyé : un brouillon reste à l'atelier. */
    static boolean visibleToClient(Quote quote) {
        return quote.getStatus() != QuoteStatus.DRAFT || quote.isRequestedByClient();
    }

    /**
     * Les fiches de la personne connectée, une par atelier fréquenté.
     *
     * <p>Chaque atelier tient sa propre fiche (migration 060) ; le portail les réunit pour que la
     * personne voie tous ses ateliers en un seul endroit. Toute ressource lue ou modifiée ici doit
     * appartenir à l'une de ces fiches.
     */
    private record PortalClient(List<Client> records) {
        Client main() {
            return records.get(0);
        }

        Set<UUID> ids() {
            return records.stream().map(Client::getId).collect(Collectors.toSet());
        }

        boolean owns(Client client) {
            return client != null && ids().contains(client.getId());
        }

        Optional<Client> inGarage(UUID garageId) {
            return records.stream()
                    .filter(c -> c.getGarages().stream().anyMatch(g -> g.getId().equals(garageId)))
                    .findFirst();
        }

        List<Garage> garages() {
            return records.stream().flatMap(c -> c.getGarages().stream()).distinct().collect(Collectors.toList());
        }
    }

    private PortalClient getPortalClient(UserPrincipal principal) {
        List<Client> records = clientRepository.findByUserIdOrderByCreatedAtAsc(principal.getId());
        if (records.isEmpty()) {
            throw new ResourceNotFoundException("Client", "userId", principal.getId());
        }
        return new PortalClient(records);
    }

    /**
     * Fiche de la personne dans cet atelier, créée à sa première réservation chez lui. C'est la
     * personne qui réserve : ses coordonnées et ses consentements sont repris de sa fiche
     * principale, jamais les notes ni l'archivage d'un autre atelier.
     */
    private Client clientForGarage(PortalClient me, Garage garage) {
        Optional<Client> existing = me.inGarage(garage.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Client source = me.main();
        Client created = Client.builder()
                .firstName(source.getFirstName())
                .lastName(source.getLastName())
                .email(source.getEmail())
                .phone(source.getPhone())
                .addressLine1(source.getAddressLine1())
                .zipCode(source.getZipCode())
                .city(source.getCity())
                .consentGiven(source.isConsentGiven())
                .consentDate(source.getConsentDate())
                .preferredCommunicationChannel(source.getPreferredCommunicationChannel())
                .emailTransactionalConsent(source.isEmailTransactionalConsent())
                .emailTransactionalConsentDate(source.getEmailTransactionalConsentDate())
                .marketingConsent(source.isMarketingConsent())
                .marketingConsentDate(source.getMarketingConsentDate())
                .pushConsent(source.isPushConsent())
                .pushConsentDate(source.getPushConsentDate())
                .smsConsent(source.isSmsConsent())
                .smsConsentDate(source.getSmsConsentDate())
                .analyticsConsent(source.isAnalyticsConsent())
                .analyticsConsentDate(source.getAnalyticsConsentDate())
                .user(source.getUser())
                .build();
        created.getGarages().add(garage);
        Client saved = clientRepository.save(created);
        auditLogService.logCurrentUser(garage.getId(), AuditAction.CLIENT_CREATED, AuditAction.ENTITY_CLIENT,
                saved.getId().toString(),
                String.format("Fiche créée par une réservation depuis le portail client — garage=%s",
                        garage.getId()));
        return saved;
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static com.monpetitatelier.entity.enums.GarageType parseGarageType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return com.monpetitatelier.entity.enums.GarageType.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
