package com.monpetitatelier.controller;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.GdprService;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/gdpr")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GdprController {

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final GdprService gdprService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Export all personal data for the current user (GDPR Article 15 - Right of access)
     */
    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> exportPersonalData(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Map<String, Object> data = new LinkedHashMap<>();

        // User account information
        Map<String, Object> userInfo = new LinkedHashMap<>();
        userInfo.put("email", user.getEmail());
        userInfo.put("firstName", user.getFirstName());
        userInfo.put("lastName", user.getLastName());
        userInfo.put("phone", user.getPhone());
        userInfo.put("role", user.getRole().name());
        userInfo.put("accountCreatedAt", user.getCreatedAt().format(FORMATTER));
        data.put("user", userInfo);

        // Fiches client : une par atelier fréquenté
        List<Client> clients = clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
        if (!clients.isEmpty()) {
            List<UUID> clientIds = clients.stream().map(Client::getId).toList();
            List<Map<String, Object>> clientsData = new ArrayList<>();
            for (Client client : clients) {
                Map<String, Object> clientInfo = new LinkedHashMap<>();
                clientInfo.put("firstName", client.getFirstName());
                clientInfo.put("lastName", client.getLastName());
                clientInfo.put("email", client.getEmail());
                clientInfo.put("phone", client.getPhone());
                clientInfo.put("addressLine1", client.getAddressLine1());
                clientInfo.put("zipCode", client.getZipCode());
                clientInfo.put("city", client.getCity());
                clientInfo.put("notes", client.getNotes());
                clientInfo.put("consentGiven", client.isConsentGiven());
                clientInfo.put("garages", client.getGarages().stream()
                        .map(Garage::getName)
                        .collect(Collectors.toList()));
                clientsData.add(clientInfo);
            }
            data.put("clients", clientsData);

            // Vehicles
            List<Vehicle> vehicles = vehicleRepository.findByClientIdIn(clientIds);
            List<Map<String, Object>> vehiclesData = vehicles.stream()
                    .map(v -> {
                        Map<String, Object> vehicleInfo = new LinkedHashMap<>();
                        vehicleInfo.put("registrationNumber", v.getRegistrationNumber());
                        vehicleInfo.put("brand", v.getBrand());
                        vehicleInfo.put("model", v.getModel());
                        vehicleInfo.put("year", v.getYear());
                        vehicleInfo.put("fuelType", v.getFuelType());
                        vehicleInfo.put("mileage", v.getMileage());
                        return vehicleInfo;
                    })
                    .collect(Collectors.toList());
            data.put("vehicles", vehiclesData);

            // Appointments
            List<Appointment> appointments = appointmentRepository.findByClientIdIn(clientIds);
            List<Map<String, Object>> appointmentsData = appointments.stream()
                    .map(a -> {
                        Map<String, Object> apptInfo = new LinkedHashMap<>();
                        apptInfo.put("garage", a.getGarage().getName());
                        apptInfo.put("service", a.getService() != null ? a.getService().getName() : null);
                        apptInfo.put("startTime", a.getStartTime().format(FORMATTER));
                        apptInfo.put("status", a.getStatus().name());
                        apptInfo.put("clientNotes", a.getClientNotes());
                        return apptInfo;
                    })
                    .collect(Collectors.toList());
            data.put("appointments", appointmentsData);

            // Repair Orders
            List<RepairOrder> repairOrders = repairOrderRepository.findByClientIdIn(clientIds);
            List<Map<String, Object>> ordersData = repairOrders.stream()
                    .map(ro -> {
                        Map<String, Object> orderInfo = new LinkedHashMap<>();
                        orderInfo.put("orderNumber", ro.getOrderNumber());
                        orderInfo.put("garage", ro.getGarage().getName());
                        orderInfo.put("status", ro.getStatus().name());
                        orderInfo.put("totalAmount", ro.getTotalAmount());
                        orderInfo.put("createdAt", ro.getCreatedAt().format(FORMATTER));
                        return orderInfo;
                    })
                    .collect(Collectors.toList());
            data.put("repairOrders", ordersData);

            // Quotes
            List<Quote> quotes = quoteRepository.findByClientIdIn(clientIds);
            List<Map<String, Object>> quotesData = quotes.stream()
                    .map(q -> {
                        Map<String, Object> quoteInfo = new LinkedHashMap<>();
                        quoteInfo.put("quoteNumber", q.getQuoteNumber());
                        quoteInfo.put("garage", q.getGarage().getName());
                        quoteInfo.put("status", q.getStatus().name());
                        quoteInfo.put("totalTtc", q.getTotalTtc());
                        quoteInfo.put("createdAt", q.getCreatedAt().format(FORMATTER));
                        return quoteInfo;
                    })
                    .collect(Collectors.toList());
            data.put("quotes", quotesData);

            // Invoices
            List<Invoice> invoices = invoiceRepository.findByClientIdIn(clientIds);
            List<Map<String, Object>> invoicesData = invoices.stream()
                    .map(i -> {
                        Map<String, Object> invoiceInfo = new LinkedHashMap<>();
                        invoiceInfo.put("invoiceNumber", i.getInvoiceNumber());
                        invoiceInfo.put("garage", i.getGarage().getName());
                        invoiceInfo.put("status", i.getStatus().name());
                        invoiceInfo.put("totalTtc", i.getTotalTtc());
                        invoiceInfo.put("issueDate", i.getIssueDate() != null ? i.getIssueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : null);
                        return invoiceInfo;
                    })
                    .collect(Collectors.toList());
            data.put("invoices", invoicesData);
        }

        data.put("exportDate", new Date());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Content-Disposition", "attachment; filename=personal-data-export.json");

        auditLogService.logCurrentUser(AuditAction.GDPR_DATA_EXPORTED, "User", user.getId().toString(),
                "Export des données personnelles du compte (art. 15 RGPD)");

        return ResponseEntity.ok()
                .headers(headers)
                .body(data);
    }

    /**
     * Update consent for marketing/communications (GDPR Article 7 - Conditions for consent)
     */
    @PatchMapping("/consent")
    @Transactional
    public ResponseEntity<?> updateConsent(@AuthenticationPrincipal UserPrincipal userPrincipal,
                                          @RequestBody Map<String, Boolean> request) {
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Le consentement est celui de la personne : il vaut pour chacune de ses fiches.
        List<Client> clients = clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
        if (!clients.isEmpty()) {
            Boolean consentGiven = request.get("consentGiven");
            if (consentGiven != null) {
                for (Client client : clients) {
                    client.setConsentGiven(consentGiven);
                    clientRepository.save(client);
                    auditLogService.logCurrentUser(AuditAction.GDPR_CONSENT_UPDATED,
                            AuditAction.ENTITY_CLIENT, client.getId().toString(),
                            "Consentement général " + (consentGiven ? "accordé" : "retiré"));
                }
            }
            return ResponseEntity.ok(Map.of(
                    "message", "Consent updated successfully",
                    "consentGiven", clients.get(0).isConsentGiven()
            ));
        }

        return ResponseEntity.ok(Map.of("message", "No client profile found"));
    }

    /**
     * Request account deletion (GDPR Article 17 - Right to erasure).
     * Requires current password confirmation to prevent unauthorized erasure.
     * Delegates full anonymization to GdprService (vehicles, messages, files, audit logs…).
     */
    @DeleteMapping("/account")
    @Transactional
    public ResponseEntity<?> deleteAccount(@AuthenticationPrincipal UserPrincipal userPrincipal,
                                           @RequestBody Map<String, String> request) {
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        String confirmPassword = request.get("password");
        if (confirmPassword == null || confirmPassword.isBlank()) {
            throw new BadRequestException("Le mot de passe de confirmation est requis.");
        }
        if (!passwordEncoder.matches(confirmPassword, user.getPassword())) {
            throw new BadRequestException("Mot de passe incorrect.");
        }

        List<Client> clients = clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
        if (!clients.isEmpty()) {
            clients.forEach(client -> gdprService.deleteClientAccount(client.getId()));
        } else {
            // Compte sans profil client (ex: mécanicien) — anonymisation minimale.
            // L'entrée est posée avant l'écrasement, tant que l'e-mail identifie encore l'acteur.
            auditLogService.logCurrentUser(AuditAction.GDPR_CLIENT_ANONYMIZED, "User",
                    user.getId().toString(),
                    "Compte " + user.getRole() + " supprimé à la demande de son titulaire "
                            + "(art. 17 RGPD) — sans profil client, anonymisation du compte seul");
            user.setEmail("deleted-" + user.getId() + "@deleted.local");
            user.setFirstName("Supprimé");
            user.setLastName("Compte");
            user.setPhone(null);
            user.setEnabled(false);
            userRepository.save(user);
        }

        return ResponseEntity.ok(Map.of(
                "message", "Compte supprimé. Toutes vos données personnelles ont été anonymisées.",
                "deletedAt", new Date()
        ));
    }
}
