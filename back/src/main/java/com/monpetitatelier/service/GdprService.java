package com.monpetitatelier.service;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.ConsentHistory;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.util.AuditAction;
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
    private final com.monpetitatelier.repository.RepairOrderRepository repairOrderRepository;
    private final UserRepository userRepository;
    private final MagicLinkRepository magicLinkRepository;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final NotificationRepository notificationRepository;
    private final com.monpetitatelier.repository.AppointmentMessageRepository appointmentMessageRepository;
    private final com.monpetitatelier.repository.AuditLogRepository auditLogRepository;
    private final com.monpetitatelier.repository.ConsentHistoryRepository consentHistoryRepository;
    private final com.monpetitatelier.repository.InspectionReportRepository inspectionReportRepository;
    private final StorageService storageService;
    private final AuditLogService auditLogService;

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

        // GDPR Consent Information (granular — EDPB Guidelines 05/2020)
        Map<String, Object> gdprInfo = new LinkedHashMap<>();
        gdprInfo.put("consentGiven", client.isConsentGiven());
        gdprInfo.put("consentDate", formatDate(client.getConsentDate()));
        gdprInfo.put("consentWithdrawnDate", formatDate(client.getConsentWithdrawnDate()));
        gdprInfo.put("consentIp", client.getConsentIp());
        gdprInfo.put("marketingConsent", client.isMarketingConsent());
        gdprInfo.put("marketingConsentDate", formatDate(client.getMarketingConsentDate()));
        gdprInfo.put("emailTransactionalConsent", client.isEmailTransactionalConsent());
        gdprInfo.put("emailTransactionalConsentDate", formatDate(client.getEmailTransactionalConsentDate()));
        gdprInfo.put("pushConsent", client.isPushConsent());
        gdprInfo.put("pushConsentDate", formatDate(client.getPushConsentDate()));
        gdprInfo.put("smsConsent", client.isSmsConsent());
        gdprInfo.put("smsConsentDate", formatDate(client.getSmsConsentDate()));
        gdprInfo.put("analyticsConsent", client.isAnalyticsConsent());
        gdprInfo.put("analyticsConsentDate", formatDate(client.getAnalyticsConsentDate()));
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
        auditLogService.logCurrentUser(garageOf(clientId), AuditAction.GDPR_DATA_EXPORTED, AuditAction.ENTITY_CLIENT,
                clientId.toString(),
                String.format("Export des données personnelles (art. 20 RGPD) : %d véhicule(s), %d rendez-vous",
                        ((List<?>) data.get("vehicles")).size(), ((List<?>) data.get("appointments")).size()));
        return data;
    }

    /**
     * Withdraw all consents (GDPR Article 7) — resets every granular consent to false
     */
    @Transactional
    public void withdrawConsent(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        LocalDateTime now = LocalDateTime.now();
        client.setConsentWithdrawnDate(now);
        client.setMarketingConsent(false);
        client.setMarketingConsentDate(null);
        client.setEmailTransactionalConsent(false);
        client.setEmailTransactionalConsentDate(null);
        client.setPushConsent(false);
        client.setPushConsentDate(null);
        client.setSmsConsent(false);
        client.setSmsConsentDate(null);
        client.setAnalyticsConsent(false);
        client.setAnalyticsConsentDate(null);
        client.setEmailOptOut(true);

        clientRepository.save(client);
        log.info("All consents withdrawn for client: {}", clientId);
        auditLogService.logCurrentUser(garageOf(clientId), AuditAction.GDPR_CONSENT_WITHDRAWN, AuditAction.ENTITY_CLIENT,
                clientId.toString(),
                "Retrait global des consentements (art. 7 RGPD) : marketing, e-mail, push, SMS, "
                        + "analytiques remis à zéro et désinscription e-mail activée");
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
        auditLogService.logCurrentUser(garageOf(clientId), AuditAction.GDPR_CONSENT_UPDATED, AuditAction.ENTITY_CLIENT,
                clientId.toString(),
                "Consentement marketing " + (consent ? "accordé" : "retiré"));
    }

    /**
     * Update all granular consents at once, with proof capture (IP + user-agent)
     */
    @Transactional
    public void updateGranularConsents(UUID clientId,
                                       Boolean emailTransactional,
                                       Boolean marketing,
                                       Boolean push,
                                       Boolean sms,
                                       Boolean analytics,
                                       String ip,
                                       String userAgent) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        LocalDateTime now = LocalDateTime.now();

        if (emailTransactional != null) {
            client.setEmailTransactionalConsent(emailTransactional);
            client.setEmailTransactionalConsentDate(emailTransactional ? now : null);
            client.setEmailOptOut(!emailTransactional);
            recordConsent(client, "EMAIL_TRANSACTIONAL", emailTransactional, ip, userAgent);
        }
        if (marketing != null) {
            client.setMarketingConsent(marketing);
            client.setMarketingConsentDate(marketing ? now : null);
            recordConsent(client, "MARKETING", marketing, ip, userAgent);
        }
        if (push != null) {
            client.setPushConsent(push);
            client.setPushConsentDate(push ? now : null);
            recordConsent(client, "PUSH", push, ip, userAgent);
        }
        if (sms != null) {
            client.setSmsConsent(sms);
            client.setSmsConsentDate(sms ? now : null);
            recordConsent(client, "SMS", sms, ip, userAgent);
        }
        if (analytics != null) {
            client.setAnalyticsConsent(analytics);
            client.setAnalyticsConsentDate(analytics ? now : null);
            recordConsent(client, "ANALYTICS", analytics, ip, userAgent);
        }
        if (ip != null) client.setConsentIp(ip);
        if (userAgent != null) client.setConsentUserAgent(userAgent.length() > 512 ? userAgent.substring(0, 512) : userAgent);

        clientRepository.save(client);
        log.info("Granular consents updated for client: {} ip={}", clientId, ip);
        List<String> touched = new ArrayList<>();
        if (emailTransactional != null) touched.add("e-mail transactionnel=" + emailTransactional);
        if (marketing != null) touched.add("marketing=" + marketing);
        if (push != null) touched.add("push=" + push);
        if (sms != null) touched.add("SMS=" + sms);
        if (analytics != null) touched.add("analytiques=" + analytics);
        if (!touched.isEmpty()) {
            auditLogService.logCurrentUser(garageOf(clientId), AuditAction.GDPR_CONSENT_UPDATED, AuditAction.ENTITY_CLIENT,
                    clientId.toString(), "Consentements mis à jour : " + String.join(", ", touched));
        }
    }

    /**
     * Right to be forgotten — GDPR Article 17.
     *
     * <p>Strategy:
     * <ol>
     *   <li>Anonymize the Client record (personal data replaced with placeholders)</li>
     *   <li>Delete all vehicles belonging to the client (physical objects = personal data)</li>
     *   <li>Delete magic links / push subscriptions / in-app notifications</li>
     *   <li>Disable the user account</li>
     *   <li>Quotes, invoices and repair orders retain their financial data but the client
     *       reference now points to the anonymized record — required for accounting retention</li>
     * </ol>
     */
    @Transactional
    public void anonymizeClient(UUID clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new IllegalArgumentException("Client not found"));

        // 1. Anonymize personal data on the Client record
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
        client.setEmailOptOut(true);
        client.setConsentWithdrawnDate(LocalDateTime.now());
        client.setMarketingConsent(false);
        client.setUnsubscribeToken(null);

        // 2. Delete vehicles (physical objects containing personal data)
        List<Vehicle> vehicles = vehicleRepository.findByClientId(clientId);
        if (!vehicles.isEmpty()) {
            // Null-out vehicle FK on appointments and repair orders before deleting
            List<UUID> vehicleIds = vehicles.stream().map(Vehicle::getId).collect(Collectors.toList());
            appointmentRepository.clearVehicleReferences(vehicleIds);
            repairOrderRepository.clearVehicleReferences(vehicleIds);
            vehicleRepository.deleteAll(vehicles);
            log.info("GDPR: deleted {} vehicle(s) for client {}", vehicles.size(), clientId);
        }

        // 3. Delete uploaded inspection photos linked to this client's repair orders
        List<InspectionReport> reports = inspectionReportRepository.findByRepairOrderClientId(clientId);
        int photosDeleted = 0;
        for (InspectionReport report : reports) {
            if (report.getItems() != null) {
                for (var item : report.getItems()) {
                    if (item.getPhotoUrl() != null) {
                        storageService.delete(item.getPhotoUrl());
                        item.setPhotoUrl(null);
                        photosDeleted++;
                    }
                }
            }
        }
        if (photosDeleted > 0) {
            log.info("GDPR: deleted {} inspection photo(s) for client {}", photosDeleted, clientId);
        }

        // 5. Anonymize content of appointment messages sent by this client
        appointmentMessageRepository.anonymizeMessagesByClientId(clientId);
        log.info("GDPR: anonymized appointment messages for client {}", clientId);

        // 6. Delete all magic links associated with this client
        List<MagicLink> magicLinks = magicLinkRepository.findByTargetId(clientId);
        if (!magicLinks.isEmpty()) {
            magicLinkRepository.deleteAll(magicLinks);
            log.info("GDPR: deleted {} magic link(s) for client {}", magicLinks.size(), clientId);
        }

        // 7. Delete push subscriptions, clear in-app notifications, and disable user account —
        // unless the same person keeps an active record in another garage: each garage holds its
        // own record (migration 060), and erasing one must not lock the person out of the others.
        User user = client.getUser();
        UUID erasedUserId = user != null ? user.getId() : null;
        boolean accountStillUsed = user != null && clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId())
                .stream().anyMatch(other -> !other.getId().equals(clientId) && !other.isAnonymized());
        if (accountStillUsed) {
            client.setUser(null);
        } else if (user != null) {
            List<PushSubscription> pushSubs = pushSubscriptionRepository.findByUser(user);
            if (!pushSubs.isEmpty()) {
                pushSubscriptionRepository.deleteAll(pushSubs);
            }

            // Detach notifications from user
            notificationRepository.clearUserReference(user.getId());

            // Delete audit logs referencing this user (RGPD droit à l'oubli)
            int logsDeleted = auditLogRepository.deleteByUserId(user.getId());
            if (logsDeleted > 0) {
                log.info("GDPR: deleted {} audit log(s) for user {}", logsDeleted, user.getId());
            }

            // 8. Disconnect and disable the user account
            client.setUser(null);
            user.setEnabled(false);
            userRepository.save(user);
        }

        clientRepository.save(client);
        log.warn("GDPR: client {} fully anonymized", clientId);
        auditAnonymization(clientId, erasedUserId, vehicles.size());
    }

    /**
     * Trace de l'effacement lui-même — la seule qui doive survivre à l'effacement.
     *
     * <p>L'entrée est écrite après {@code deleteByUserId} : le journal du compte supprimé est
     * vidé juste avant, une entrée posée en amont disparaîtrait avec lui. Quand c'est le client
     * qui demande son propre effacement, on ne réinscrit pas son identité dans
     * {@code audit_logs} — seul l'identifiant technique du dossier y figure. Quand l'acteur est
     * un tiers (atelier, admin) ou qu'il n'y en a pas (purge de rétention), le journal le nomme.
     */
    /**
     * Atelier de la fiche client (une fiche n'appartient qu'à un atelier depuis la migration 060),
     * pour que l'entrée d'audit soit visible de son gérant.
     */
    private UUID garageOf(UUID clientId) {
        return clientRepository.findById(clientId)
                .flatMap(c -> c.getGarages().stream().findFirst())
                .map(g -> g.getId())
                .orElse(null);
    }

    private void auditAnonymization(UUID clientId, UUID erasedUserId, int vehiclesDeleted) {
        String detail = String.format(
                "Client anonymisé (droit à l'oubli, art. 17 RGPD) — %d véhicule(s) supprimé(s), "
                        + "documents comptables conservés", vehiclesDeleted);
        UUID actorId = auditLogService.currentUserId();
        if (actorId == null) {
            auditLogService.log(garageOf(clientId), null, null, AuditAction.GDPR_CLIENT_ANONYMIZED, AuditAction.ENTITY_CLIENT,
                    clientId.toString(), detail + " — déclenché hors session (purge de rétention)");
        } else if (actorId.equals(erasedUserId)) {
            auditLogService.log(garageOf(clientId), null, null, AuditAction.GDPR_CLIENT_ANONYMIZED, AuditAction.ENTITY_CLIENT,
                    clientId.toString(), detail + " — demandé par le client lui-même");
        } else {
            auditLogService.logCurrentUser(garageOf(clientId), AuditAction.GDPR_CLIENT_ANONYMIZED, AuditAction.ENTITY_CLIENT,
                    clientId.toString(), detail);
        }
    }

    /**
     * Permanently delete client account (GDPR Article 17)
     * Delegates to anonymizeClient which handles the full cleanup.
     * Financial records (invoices, quotes, repair orders) are retained per
     * French accounting law but reference the anonymized client.
     */
    @Transactional
    public void deleteClientAccount(UUID clientId) {
        anonymizeClient(clientId);
        log.warn("GDPR: deleteClientAccount completed for client {}", clientId);
    }

    private void recordConsent(Client client, String type, boolean granted, String ip, String userAgent) {
        ConsentHistory history = ConsentHistory.builder()
                .client(client)
                .consentType(type)
                .granted(granted)
                .ipAddress(ip != null && ip.length() <= 45 ? ip : null)
                .userAgent(userAgent != null ? (userAgent.length() > 512 ? userAgent.substring(0, 512) : userAgent) : null)
                .build();
        consentHistoryRepository.save(history);
    }

    private String formatDate(LocalDateTime date) {
        return date != null ? date.format(DATE_FORMATTER) : null;
    }
}
