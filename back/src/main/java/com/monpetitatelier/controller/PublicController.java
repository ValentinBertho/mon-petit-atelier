package com.monpetitatelier.controller;

import com.monpetitatelier.util.BotCheck;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.util.WorkshopClock;
import com.monpetitatelier.dto.request.BookingSessionRequest;
import com.monpetitatelier.dto.request.ConfirmBookingRequest;
import com.monpetitatelier.dto.request.HoldSlotRequest;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.dto.response.*;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class PublicController {

    private final GarageManagementService garageManagementService;
    private final AppointmentService appointmentService;
    private final OnlineBookingService onlineBookingService;
    private final AuthService authService;
    private final EmailService emailService;
    private final ClientRepository clientRepository;
    private final SlotReservationService slotReservationService;
    private final WorkshopCreationRequestRepository workshopCreationRequestRepository;
    private final com.monpetitatelier.repository.DemoTrialRepository demoTrialRepository;
    private final MagicLinkService magicLinkService;
    private final GarageModuleService garageModuleService;
    private final ClosureDayService closureDayService;
    private final AppProperties appProperties;
    private final com.monpetitatelier.service.AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Value("${app.admin.notification-email:}")
    private String adminNotificationEmail;

    /**
     * Résout un atelier par son slug et vérifie qu'il est toujours actif.
     *
     * <p>Un atelier désactivé par l'admin doit disparaître de l'espace public : sans ce contrôle,
     * sa page vitrine et son tunnel de réservation restaient servis, et des clients continuaient
     * de réserver chez un atelier fermé.
     */
    private Garage resolveActiveGarage(String slug) {
        Garage garage = garageManagementService.getGarageBySlug(slug);
        if (!garage.isActive()) {
            throw new ResourceNotFoundException("Garage", "slug", slug);
        }
        return garage;
    }

    /**
     * Idem, plus la vérification du module BOOKING.
     *
     * <p>{@code ModuleAccessInterceptor} ne peut pas couvrir ces routes : il extrait un
     * {@code garageId} de l'URL, or les routes publiques sont adressées par slug. Sans ce contrôle,
     * un atelier BOOKING désactivé continuait d'encaisser des réservations qu'il ne pouvait pas
     * voir dans son agenda (403 côté back-office) — le client recevait pourtant sa confirmation.
     */
    private Garage resolveBookableGarage(String slug) {
        Garage garage = garageManagementService.getGarageBySlug(slug);
        onlineBookingService.requireBookable(garage);
        return garage;
    }

    private static final java.util.regex.Pattern EMAIL_FORMAT =
            java.util.regex.Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @PostMapping("/workshop-requests")
    @Transactional
    public ResponseEntity<?> createWorkshopRequest(@RequestBody java.util.Map<String, String> request) {
        String workshopName = trimToNull(request.get("workshopName"));
        String firstName = trimToNull(request.get("contactFirstName"));
        String lastName = trimToNull(request.get("contactLastName"));
        String email = trimToNull(request.get("email"));
        if (workshopName == null || email == null || firstName == null || lastName == null) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Champs obligatoires manquants"));
        }
        if (email.length() > 180 || !EMAIL_FORMAT.matcher(email).matches()) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Adresse e-mail invalide"));
        }
        if (workshopName.length() > 180 || firstName.length() > 120 || lastName.length() > 120
                || length(request.get("phone")) > 30 || length(request.get("city")) > 120
                || length(request.get("message")) > 2500) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Un champ est trop long"));
        }
        GarageType garageType;
        try {
            String type = trimToNull(request.get("garageType"));
            garageType = type == null ? GarageType.AUTO : GarageType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Type d'atelier inconnu"));
        }

        java.util.Map<String, Object> accepted = java.util.Map.of(
                "status", WorkshopRequestStatus.PENDING.name(),
                "message", "Demande envoyée, notre équipe reviendra vers vous rapidement.");

        // Robot : même réponse qu'une demande reçue, pour ne pas lui apprendre ce qui l'a trahi.
        if (BotCheck.looksAutomated(request.get("website"), request.get("fillMs"))) {
            log.info("[PUBLIC] Demande d'atelier écartée (anti-robot) pour {}", LogMask.email(email));
            return ResponseEntity.status(HttpStatus.CREATED).body(accepted);
        }
        // Une demande par adresse et par jour : la même adresse saisie en boucle ne reçoit pas un
        // e-mail à chaque fois, et la liste de l'admin ne se remplit pas de doublons.
        if (workshopCreationRequestRepository.existsByEmailIgnoreCaseAndCreatedAtAfter(
                email, java.time.LocalDateTime.now().minusHours(24))) {
            log.info("[PUBLIC] Demande d'atelier en double sous 24 h ignorée pour {}", LogMask.email(email));
            return ResponseEntity.status(HttpStatus.CREATED).body(accepted);
        }

        String referral = com.monpetitatelier.util.SignupSource.referral(request.get("referral"));
        WorkshopCreationRequest created = workshopCreationRequestRepository.save(WorkshopCreationRequest.builder()
                .workshopName(workshopName)
                .contactFirstName(firstName)
                .contactLastName(lastName)
                .email(email)
                .phone(trimToNull(request.get("phone")))
                .city(trimToNull(request.get("city")))
                .message(request.getOrDefault("message", ""))
                .garageType(garageType)
                .referral(referral)
                .referralOther(com.monpetitatelier.util.SignupSource.referralOther(referral, request.get("referralOther")))
                .campaign(com.monpetitatelier.util.SignupSource.campaign(request.get("campaign")))
                .trialToken(knownTrialToken(request.get("trialToken")))
                .status(WorkshopRequestStatus.PENDING)
                .build());

        notifyWorkshopRequest(created);

        return ResponseEntity.status(HttpStatus.CREATED).body(accepted);
    }

    /** Jeton d'un essai fait depuis ce navigateur, gardé seulement s'il correspond à un essai connu. */
    private String knownTrialToken(String raw) {
        String token = com.monpetitatelier.util.SignupSource.token(raw);
        try {
            return token != null && demoTrialRepository.existsByTrialToken(token) ? token : null;
        } catch (Exception e) {
            log.warn("[PUBLIC] Jeton d'essai non vérifié : {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }

    /**
     * Accusé de réception au garagiste et alerte à l'équipe. Un e-mail en échec ne fait pas échouer
     * la demande : elle est enregistrée et reste visible dans l'admin.
     */
    private void notifyWorkshopRequest(WorkshopCreationRequest request) {
        try {
            emailService.sendWorkshopRequestReceivedEmail(request.getEmail(), request.getContactFirstName(),
                    request.getWorkshopName());
        } catch (Exception e) {
            log.warn("[PUBLIC] Accusé de réception de demande d'atelier non envoyé à {} : {}",
                    LogMask.email(request.getEmail()), e.getMessage());
        }
        if (adminNotificationEmail == null || adminNotificationEmail.isBlank()) {
            log.warn("[PUBLIC] Nouvelle demande d'atelier, mais aucune adresse ADMIN_NOTIFICATION_EMAIL pour prévenir l'équipe");
            return;
        }
        try {
            GarageType type = request.getGarageType() != null ? request.getGarageType() : GarageType.AUTO;
            emailService.sendWorkshopRequestAdminNotification(adminNotificationEmail.trim(), request.getWorkshopName(),
                    type.label(), request.getContactFirstName() + " " + request.getContactLastName(), request.getEmail(),
                    request.getPhone(), request.getCity(), request.getMessage(), request.getId(),
                    request.getContactFirstName());
        } catch (Exception e) {
            log.warn("[PUBLIC] Alerte de nouvelle demande d'atelier non envoyée : {}", e.getMessage());
        }
    }

    @GetMapping("/garages/{slug}")
    public ResponseEntity<GaragePublicResponse> getGaragePublicPage(@PathVariable String slug) {
        Garage garage = resolveActiveGarage(slug);
        boolean bookingEnabled = !garage.isDemo()
                && garageModuleService.isModuleEnabled(garage.getId(), GarageModule.BOOKING);

        List<GarageServiceResponse> services = garage.getServices().stream()
                .filter(s -> s.isActive() && s.isBookable())
                .map(this::mapToServiceResponse)
                .collect(Collectors.toList());

        // Sans réservation en ligne, les horaires restent affichés : le client peut appeler ou passer.
        List<AvailabilityResponse> availabilities = garage.getAvailabilities().stream()
                .filter(Availability::isActive)
                .map(this::mapToAvailabilityResponse)
                .collect(Collectors.toList());

        LocalDate today = WorkshopClock.now().toLocalDate();
        List<PublicClosureResponse> closures = closureDayService.closuresBetween(garage, today, today.plusDays(60)).stream()
                .map(closure -> new PublicClosureResponse(closure.date(),
                        closure.holiday() != null ? closure.holiday().label() : null))
                .toList();

        GaragePublicResponse response = GaragePublicResponse.builder()
                .garageType(garage.getGarageType() != null ? garage.getGarageType().name() : null)
                .name(garage.getName())
                .slug(garage.getSlug())
                .addressLine1(garage.getAddressLine1())
                .zipCode(garage.getZipCode())
                .city(garage.getCity())
                .phone(garage.getPhone())
                .email(garage.getEmail())
                .description(garage.getDescription())
                .logoUrl(garage.getLogoUrl())
                .coverPhotoUrl(garage.getCoverPhotoUrl())
                .facade(FacadeResponse.of(garage.getFacade()))
                .services(services)
                .availabilities(availabilities)
                .certifications(garage.getCertifications())
                .bookingEnabled(bookingEnabled)
                .upcomingClosures(closures)
                .indexable(garageManagementService.isIndexable(garage))
                .build();

        return ResponseEntity.ok(response);
    }

    /** Pages des ateliers pour les moteurs de recherche, servies par le site sous {@code /sitemap-garages.xml}. */
    @GetMapping(value = "/sitemap-garages.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String getGarageSitemap() {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (Garage garage : garageManagementService.getIndexableGarages()) {
            xml.append("  <url><loc>").append(appProperties.getUrl()).append("/garage/")
                    .append(UriUtils.encodePathSegment(garage.getSlug(), StandardCharsets.UTF_8).replace("&", "&amp;"))
                    .append("</loc><lastmod>").append(garage.getUpdatedAt().toLocalDate()).append("</lastmod></url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    @GetMapping("/garages/{slug}/slots")
    public ResponseEntity<List<TimeSlotResponse>> getAvailableSlots(@PathVariable String slug,
                                                                     @RequestParam LocalDate date,
                                                                     @RequestParam UUID serviceId) {
        Garage garage = resolveBookableGarage(slug);
        List<TimeSlotResponse> slots = appointmentService.getAvailableSlots(garage.getId(), date, serviceId)
                .stream()
                .map(ts -> TimeSlotResponse.builder()
                        .startTime(ts.startTime())
                        .endTime(ts.endTime())
                        .available(true)
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(slots);
    }

    /**
     * Find the nearest available slots when the requested date has none.
     */
    @GetMapping("/garages/{slug}/nearest-slots")
    public ResponseEntity<List<NearestSlotResponse>> getNearestSlots(
            @PathVariable String slug,
            @RequestParam LocalDate requestedDate,
            @RequestParam UUID serviceId,
            @RequestParam(defaultValue = "5") int maxResults) {

        Garage garage = resolveBookableGarage(slug);
        List<NearestSlotResponse> nearest = appointmentService
                .getNearestAvailableSlots(garage.getId(), requestedDate, serviceId, maxResults, 30)
                .stream()
                .map(ns -> NearestSlotResponse.builder()
                        .date(ns.date())
                        .startTime(ns.startTime())
                        .endTime(ns.endTime())
                        .build())
                .collect(Collectors.toList());

        return ResponseEntity.ok(nearest);
    }

    /**
     * Step 1 of the new booking flow: hold a slot and send OTP.
     */
    @PostMapping("/garages/{slug}/hold")
    @Transactional
    public ResponseEntity<HoldSlotResponse> holdSlot(@PathVariable String slug,
                                                      @Valid @RequestBody HoldSlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(slotReservationService.holdSlot(resolveBookableGarage(slug), request));
    }

    /**
     * Step 2 of the new booking flow: verify OTP and create the appointment.
     */
    @PostMapping("/garages/{slug}/confirm")
    // Suspend the class-level read-only transaction so the appointment insert runs in its OWN
    // fresh SERIALIZABLE transaction (via BookingRetryService) — otherwise it would join this
    // thread's transaction and the SERIALIZABLE isolation would be silently ignored.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public ResponseEntity<AppointmentResponse> confirmBooking(@PathVariable String slug,
                                                               @Valid @RequestBody ConfirmBookingRequest request) {
        Garage garage = resolveBookableGarage(slug);
        log.info("[RDV] Confirmation réservation → garage={}", garage.getId());
        Appointment appointment = onlineBookingService.confirm(garage, request.getSessionToken(), request.getOtpCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToAppointmentResponse(appointment));
    }

    /** Nouveau code. Une réservation expirée repart pour dix minutes si son créneau est resté libre. */
    @PostMapping("/garages/{slug}/resend-otp")
    @Transactional
    public ResponseEntity<HoldSlotResponse> resendOtp(@PathVariable String slug,
                                                      @Valid @RequestBody BookingSessionRequest request) {
        return ResponseEntity.ok(slotReservationService.resendOtp(resolveBookableGarage(slug), request.getSessionToken()));
    }

    /** Réservation en attente de son code, pour la page ouverte depuis l'e-mail sur un autre appareil. */
    @PostMapping("/garages/{slug}/booking-status")
    public ResponseEntity<HoldStatusResponse> getBookingStatus(@PathVariable String slug,
                                                               @Valid @RequestBody BookingSessionRequest request) {
        return ResponseEntity.ok(slotReservationService.getStatus(resolveBookableGarage(slug).getId(),
                request.getSessionToken()));
    }

    /** Le client revient choisir un autre créneau : le sien est rendu tout de suite. */
    @PostMapping("/garages/{slug}/booking-release")
    @Transactional
    public ResponseEntity<Void> releaseBooking(@PathVariable String slug,
                                               @Valid @RequestBody BookingSessionRequest request) {
        slotReservationService.release(resolveBookableGarage(slug).getId(), request.getSessionToken());
        return ResponseEntity.noContent().build();
    }

    /**
     * « Recevoir un lien d'accès » : un client qui a perdu ou déjà utilisé son lien en redemande
     * un par e-mail. Toujours 204, connue ou pas : la réponse ne dit pas si l'adresse est cliente.
     */
    @PostMapping("/client-access")
    @Transactional
    public ResponseEntity<Void> requestClientAccess(@RequestBody java.util.Map<String, String> body) {
        String email = body != null && body.get("email") != null ? body.get("email").trim() : "";
        if (email.isEmpty() || email.length() > 254 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new com.monpetitatelier.exception.BadRequestException("Adresse e-mail invalide.");
        }
        clientRepository.findByEmailIgnoreCase(email).stream()
                .filter(c -> c.getEmail() != null)
                .findFirst()
                .ifPresent(client -> {
                    String link = magicLinkService.createPortalAccessLink(client);
                    if (link == null) return;
                    try {
                        emailService.sendPortalAccessEmail(client.getEmail(), client.getFirstName(), link);
                    } catch (Exception e) {
                        log.warn("[ACCES-CLIENT] Envoi du lien en échec pour {}", LogMask.email(client.getEmail()));
                    }
                });
        return ResponseEntity.noContent().build();
    }

    /**
     * Désinscription des e-mails automatiques. En POST : un GET serait déclenché par les antivirus et
     * les aperçus de messagerie qui visitent les liens, et désinscrirait le client à son insu. Le lien
     * de l'e-mail ouvre la page {@code /desinscription} du front, qui appelle cette route sur confirmation.
     */
    @PostMapping("/unsubscribe")
    @Transactional
    public ResponseEntity<Void> unsubscribe(@RequestParam String token) {
        Client client = clientRepository.findByUnsubscribeToken(token).orElse(null);
        if (client == null) {
            return ResponseEntity.notFound().build();
        }
        if (!client.isEmailOptOut()) {
            client.setEmailOptOut(true);
            clientRepository.save(client);
            // Route publique, sans session : l'acteur est le porteur du lien, pas un compte.
            auditLogService.logAnonymous(com.monpetitatelier.util.AuditAction.GDPR_EMAIL_UNSUBSCRIBE,
                    com.monpetitatelier.util.AuditAction.ENTITY_CLIENT, client.getId().toString(),
                    "Désinscription des e-mails automatiques via le lien de désabonnement");
        }
        return ResponseEntity.noContent().build();
    }

    /**
     * Exchanges a magic-link token for a short-lived JWT.
     * Called by the Angular /magic-link handler before navigating to the portal.
     *
     * GET /public/magic-link/auth?token=xxx
     */
    @GetMapping("/magic-link/auth")
    @Transactional
    public ResponseEntity<AuthResponse> authenticateWithMagicLink(@RequestParam String token,
                                                                  jakarta.servlet.http.HttpServletResponse httpResponse) {
        com.monpetitatelier.entity.MagicLink magicLink = magicLinkService.validateAndConsume(token);
        if (magicLink == null) {
            return ResponseEntity.status(HttpStatus.GONE).build(); // 410 — expired or already used
        }

        Client client = magicLink.getClient();
        if (client == null || client.getEmail() == null || client.getEmail().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).build();
        }

        User user = authService.findOrCreateUserForClient(client);
        // Une fiche client peut être reliée au compte d'un administrateur (même e-mail) : un lien
        // magique n'ouvre jamais de session ADMIN, qui exige mot de passe et second facteur.
        if (user.getRole() == com.monpetitatelier.entity.enums.UserRole.ADMIN) {
            log.warn("[MAGIC-LINK] Refusé : la fiche {} est reliée à un compte administrateur", client.getId());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        // Persist the newly-created user back on the client if needed
        if (client.getUser() == null) {
            client.setUser(user);
            clientRepository.save(client);
        }

        String redirectUrl = magicLinkService.buildRedirectPath(magicLink.getLinkType(), magicLink.getTargetId());
        AuthResponse response = authService.generateAuthResponseForUser(user, client.getId(), redirectUrl);

        // Le front ne garde pas le jeton : la session du client tient dans le cookie httpOnly.
        com.monpetitatelier.util.AuthCookies.writeSession(httpResponse, response.getToken(), response.getRefreshToken());

        log.info("[MAGIC-LINK] Auth OK → client={} type={} redirect={}", client.getId(), magicLink.getLinkType(), redirectUrl);
        return ResponseEntity.ok(response);
    }

    // ---- Private helpers ----

    @PostMapping("/garages/{slug}/contact")
    @Transactional(readOnly = false)
    public ResponseEntity<Void> sendContactForm(@PathVariable String slug,
                                                @RequestBody @Valid com.monpetitatelier.dto.request.ContactFormRequest request) {
        Garage garage = resolveActiveGarage(slug);
        if (garage.isDemo() || garage.getEmail() == null || garage.getEmail().isBlank()) {
            return ResponseEntity.ok().build();
        }
        if (BotCheck.looksAutomated(request.getWebsite(), request.getFillMs())) {
            log.info("[CONTACT] Message écarté (anti-robot) pour garage={}", garage.getId());
            return ResponseEntity.ok().build();
        }

        String html = "<div style=\"font-family:Arial,sans-serif;max-width:600px;margin:0 auto\">"
                + "<h2 style=\"color:#E8531A\">Nouveau message via votre page de réservation</h2>"
                + "<table style=\"width:100%\">"
                + "<tr><td style=\"color:#6B7280;padding:4px 0;width:120px\"><b>Nom :</b></td><td>" + escapeHtml(request.getName()) + "</td></tr>"
                + "<tr><td style=\"color:#6B7280;padding:4px 0\"><b>Email :</b></td><td>" + escapeHtml(request.getEmail()) + "</td></tr>"
                + "<tr><td style=\"color:#6B7280;padding:4px 0\"><b>Téléphone :</b></td><td>" + (request.getPhone() != null ? escapeHtml(request.getPhone()) : "—") + "</td></tr>"
                + "</table>"
                + "<div style=\"margin-top:16px;padding:16px;background:#F9FAFB;border-radius:8px;border-left:4px solid #E8531A\">"
                + "<b>Message :</b><br><br>" + escapeHtml(request.getMessage()).replace("\n", "<br>")
                + "</div>"
                + "<p style=\"color:#9CA3AF;font-size:12px;margin-top:24px\">Envoyé depuis votre page publique de prise de rendez-vous.</p>"
                + "</div>";

        // Build subject
        String subject = "[Contact page] " + garage.getName()
                + (request.getSubject() != null && !request.getSubject().isBlank()
                   ? " — " + request.getSubject() : "");

        emailService.sendEmail(garage.getEmail(), subject, html);
        log.info("[CONTACT] Message reçu pour garage={} de={}", garage.getId(), LogMask.email(request.getEmail()));
        return ResponseEntity.ok().build();
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private AppointmentResponse mapToAppointmentResponse(Appointment appointment) {
        return AppointmentResponse.builder()
                .id(appointment.getId())
                .startTime(appointment.getStartTime())
                .endTime(appointment.getEndTime())
                .status(appointment.getStatus().name())
                .notes(appointment.getNotes())
                .clientNotes(appointment.getClientNotes())
                .clientFullName(appointment.getClient() != null
                        ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                        : null)
                .clientPhone(appointment.getClient() != null ? appointment.getClient().getPhone() : null)
                .vehicleInfo(appointment.getClientVehicleLabel())
                .serviceName(appointment.getService() != null ? appointment.getService().getName() : null)
                .serviceDuration(appointment.getService() != null ? appointment.getService().getDurationMinutes() : null)
                .mechanicFullName(appointment.getMechanic() != null
                        ? appointment.getMechanic().getFirstName() + " " + appointment.getMechanic().getLastName()
                        : null)
                .createdAt(appointment.getCreatedAt())
                .build();
    }

    private GarageServiceResponse mapToServiceResponse(GarageService service) {
        return GarageServiceResponse.builder()
                .id(service.getId())
                .name(service.getName())
                .description(service.getDescription())
                .durationMinutes(service.getDurationMinutes())
                .estimatedPrice(service.getEstimatedPrice())
                .active(service.isActive())
                .category(service.getCategory())
                .build();
    }

    private AvailabilityResponse mapToAvailabilityResponse(Availability availability) {
        return AvailabilityResponse.builder()
                .id(availability.getId())
                .dayOfWeek(availability.getDayOfWeek().name())
                .startTime(availability.getStartTime())
                .endTime(availability.getEndTime())
                .slotDurationMinutes(availability.getSlotDurationMinutes())
                .active(availability.isActive())
                .build();
    }
}
