package com.monpetitatelier.service;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GdprService {

    private final ClientRepository clientRepository;
    private final AppointmentRepository appointmentRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Export all personal data for a client in JSON format (GDPR Article 20)
     */
    public Map<String, Object> exportClientData(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        Map<String, Object> data = new LinkedHashMap<>();

        // Personal Information
        Map<String, Object> personalInfo = new LinkedHashMap<>();
        personalInfo.put("firstName", client.getFirstName());
        personalInfo.put("lastName", client.getLastName());
        personalInfo.put("email", client.getEmail());
        personalInfo.put("phone", client.getPhone());
        personalInfo.put("addressLine1", client.getAddressLine1());
        personalInfo.put("zipCode", client.getZipCode());
        personalInfo.put("city", client.getCity());
        personalInfo.put("notes", client.getNotes());
        data.put("personalInformation", personalInfo);

        // GDPR Consent Information
        Map<String, Object> gdprInfo = new LinkedHashMap<>();
        gdprInfo.put("consentGiven", client.isConsentGiven());
        gdprInfo.put("consentDate", formatDate(client.getConsentDate()));
        gdprInfo.put("consentWithdrawnDate", formatDate(client.getConsentWithdrawnDate()));
        gdprInfo.put("marketingConsent", client.isMarketingConsent());
        gdprInfo.put("marketingConsentDate", formatDate(client.getMarketingConsentDate()));
        gdprInfo.put("preferredCommunicationChannel", client.getPreferredCommunicationChannel() != null
                ? client.getPreferredCommunicationChannel().name() : null);
        data.put("gdprConsents", gdprInfo);

        // Associated Garages
        List<Map<String, Object>> garages = client.getGarages().stream()
                .map(garage -> {
                    Map<String, Object> g = new LinkedHashMap<>();
                    g.put("name", garage.getName());
                    g.put("email", garage.getEmail());
                    g.put("phone", garage.getPhone());
                    g.put("address", garage.getAddressLine1() + ", " + garage.getZipCode() + " " + garage.getCity());
                    return g;
                })
                .collect(Collectors.toList());
        data.put("associatedGarages", garages);

        // Vehicles
        List<Map<String, Object>> vehicles = vehicleRepository.findByClientId(client.getId()).stream()
                .map(vehicle -> {
                    Map<String, Object> v = new LinkedHashMap<>();
                    v.put("registrationNumber", vehicle.getRegistrationNumber());
                    v.put("brand", vehicle.getBrand());
                    v.put("model", vehicle.getModel());
                    v.put("year", vehicle.getYear());
                    v.put("fuelType", vehicle.getFuelType());
                    v.put("vin", vehicle.getVin());
                    return v;
                })
                .collect(Collectors.toList());
        data.put("vehicles", vehicles);

        // Appointments
        List<Map<String, Object>> appointments = appointmentRepository.findAll().stream()
                .filter(appt -> appt.getClient() != null && appt.getClient().getId().equals(clientId))
                .map(appt -> {
                    Map<String, Object> a = new LinkedHashMap<>();
                    a.put("date", formatDate(appt.getStartTime()));
                    a.put("status", appt.getStatus().name());
                    a.put("garageName", appt.getGarage() != null ? appt.getGarage().getName() : null);
                    a.put("serviceName", appt.getService() != null ? appt.getService().getName() : null);
                    a.put("clientNotes", appt.getClientNotes());
                    a.put("garageNotes", appt.getNotes());
                    return a;
                })
                .collect(Collectors.toList());
        data.put("appointments", appointments);

        // Account Information
        if (client.getUser() != null) {
            Map<String, Object> account = new LinkedHashMap<>();
            account.put("email", client.getUser().getEmail());
            account.put("role", client.getUser().getRole().name());
            account.put("createdAt", formatDate(client.getCreatedAt()));
            data.put("accountInformation", account);
        }

        // Export Metadata
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("exportDate", formatDate(LocalDateTime.now()));
        metadata.put("exportedBy", "GDPR Data Export Request");
        metadata.put("dataController", "Mon Petit Atelier");
        data.put("metadata", metadata);

        log.info("GDPR data export completed for client: {}", clientId);
        return data;
    }

    /**
     * Withdraw all consents (GDPR Article 7)
     */
    @Transactional
    public void withdrawConsent(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        LocalDateTime now = LocalDateTime.now();
        client.setConsentWithdrawnDate(now);
        client.setMarketingConsent(false);
        client.setMarketingConsentDate(null);

        clientRepository.save(client);
        log.info("Consent withdrawn for client: {}", clientId);
    }

    /**
     * Update marketing consent
     */
    @Transactional
    public void updateMarketingConsent(UUID clientId, boolean consent) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        client.setMarketingConsent(consent);
        client.setMarketingConsentDate(consent ? LocalDateTime.now() : null);

        clientRepository.save(client);
        log.info("Marketing consent updated for client: {} - consent: {}", clientId, consent);
    }

    /**
     * Right to be forgotten (GDPR Article 17)
     * Anonymizes personal data while keeping transaction history for legal requirements
     */
    @Transactional
    public void anonymizeClient(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        // Anonymize personal data
        String anonymizedId = "ANONYMIZED_" + clientId.toString().substring(0, 8);
        client.setFirstName("Anonymisé");
        client.setLastName(anonymizedId);
        client.setEmail(anonymizedId + "@anonymized.local");
        client.setPhone(null);
        client.setAddressLine1(null);
        client.setZipCode(null);
        client.setCity(null);
        client.setNotes("Compte anonymisé sur demande RGPD");
        client.setAnonymized(true);
        client.setConsentWithdrawnDate(LocalDateTime.now());
        client.setMarketingConsent(false);

        // Disconnect from user account
        if (client.getUser() != null) {
            User user = client.getUser();
            client.setUser(null);
            // Optionally disable or delete the user account
            user.setEnabled(false);
            userRepository.save(user);
        }

        clientRepository.save(client);
        log.info("Client anonymized: {}", clientId);
    }

    /**
     * Permanently delete client account (GDPR Article 17)
     * Only allowed if no legal obligation to retain data
     */
    @Transactional
    public void deleteClientAccount(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        // Check if client has any appointments (legal requirement to keep records)
        long appointmentCount = appointmentRepository.findAll().stream()
                .filter(appt -> appt.getClient() != null && appt.getClient().getId().equals(clientId))
                .count();

        if (appointmentCount > 0) {
            // If there are appointments, we must anonymize instead of delete
            throw new IllegalStateException(
                    "Cannot delete account with existing appointments. Account will be anonymized instead for legal compliance."
            );
        }

        // Disconnect from user account
        if (client.getUser() != null) {
            User user = client.getUser();
            client.setUser(null);
            clientRepository.save(client); // Save to break relationship
            userRepository.delete(user);
        }

        // Delete vehicles
        List<Vehicle> vehicles = vehicleRepository.findByClientId(clientId);
        vehicleRepository.deleteAll(vehicles);

        // Delete client
        clientRepository.delete(client);
        log.warn("Client account permanently deleted: {}", clientId);
    }

    private String formatDate(LocalDateTime date) {
        return date != null ? date.format(DATE_FORMATTER) : null;
    }
}
