package com.monpetitatelier.controller;

import com.monpetitatelier.util.BotCheck;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.dto.request.ConfirmBookingRequest;
import com.monpetitatelier.dto.request.HoldSlotRequest;
import com.monpetitatelier.dto.request.ResendOtpRequest;
import com.monpetitatelier.dto.response.*;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.SlotReservationRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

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
    private final BookingRetryService bookingRetryService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final EmailService emailService;
    private final ClientRepository clientRepository;
    private final SlotReservationService slotReservationService;
    private final SlotReservationRepository slotReservationRepository;
    private final WorkshopCreationRequestRepository workshopCreationRequestRepository;
    private final com.monpetitatelier.repository.DemoTrialRepository demoTrialRepository;
    private final SmsService smsService;
    private final AutomationSettingsService automationSettingsService;
    private final NotificationTriggerService notificationTriggerService;
    private final MagicLinkService magicLinkService;
    private final GarageModuleService garageModuleService;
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
        Garage garage = resolveActiveGarage(slug);
        garageModuleService.requireModule(garage.getId(), GarageModule.BOOKING);
        // Atelier d'essai : la réservation envoie un code par e-mail à l'adresse saisie, ce qui en
        // ferait un relais d'e-mails vers n'importe qui.
        if (garage.isDemo()) {
            throw new BadRequestException("La réservation en ligne est désactivée sur un atelier d'essai.");
        }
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

        // Module BOOKING désactivé : la vitrine reste consultable (adresse, horaires, prestations)
        // mais on n'expose aucun créneau, pour que le front masque le tunnel de réservation.
        List<AvailabilityResponse> availabilities = bookingEnabled
                ? garage.getAvailabilities().stream()
                        .filter(Availability::isActive)
                        .map(this::mapToAvailabilityResponse)
                        .collect(Collectors.toList())
                : List.of();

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
                .services(services)
                .availabilities(availabilities)
                .certifications(garage.getCertifications())
                .bookingEnabled(bookingEnabled)
                .build();

        return ResponseEntity.ok(response);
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
        Garage garage = resolveBookableGarage(slug);
        // Enrich the request with the garage name for the OTP email
        request.setGarageName(garage.getName());
        HoldSlotResponse response = slotReservationService.holdSlot(garage.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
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

        // Verify OTP and mark reservation as confirmed
        SlotReservation reservation = slotReservationService.confirmReservation(
                request.getSessionToken(), request.getOtpCode());
        // Le créneau a été réservé sur la page d'un atelier : il ne peut pas être confirmé sur
        // celle d'un autre (rendez-vous créé chez B avec la prestation et les horaires de A).
        if (!garage.getId().equals(reservation.getGarageId())) {
            throw new com.monpetitatelier.exception.BadRequestException(
                    "Cette réservation ne correspond pas à cet atelier.");
        }

        // Find or create client
        Client client = findOrCreateClient(reservation, garage);

        Vehicle vehicle = garage.getGarageType() == com.monpetitatelier.entity.enums.GarageType.CYCLE
                ? findOrCreateBike(reservation, garage, client)
                : findOrCreateCar(reservation, garage, client);

        // Get service
        GarageService garageService = garageManagementService.getBookableService(reservation.getServiceId(), garage.getId());

        // Create the appointment in its own SERIALIZABLE transaction, with retry on serialization
        // conflicts (concurrent bookings on the same slot). The builder runs fresh on each attempt.
        final Vehicle bookedVehicle = vehicle;
        final AppointmentStatus initialStatus = automationSettingsService.getForGarageOrDefault(garage.getId())
                .isBookingAutoConfirm() ? AppointmentStatus.CONFIRMED : AppointmentStatus.PENDING;
        Appointment saved = bookingRetryService.createWithRetry(garage.getId(), () -> Appointment.builder()
                .bookedOnline(true)
                .startTime(reservation.getStartTime())
                .endTime(reservation.getEndTime())
                .status(initialStatus)
                .clientNotes(reservation.getClientNotes())
                .garage(garage)
                .client(client)
                .vehicle(bookedVehicle)
                .service(garageService)
                .build());

        // Notifie le garage du nouveau RDV (push + in-app)
        try { notificationTriggerService.notifyGarageNewAppointment(saved); } catch (Exception e) { log.warn("[PUBLIC] Action non-bloquante (notification/email) en échec: {}", e.getMessage()); }

        // Handle first-connection email + appointment confirmation
        handleClientAuthentication(client, saved, garage);

        return ResponseEntity.status(HttpStatus.CREATED).body(mapToAppointmentResponse(saved));
    }

    /** Véhicule d'une réservation chez un atelier auto : retrouvé ou créé par sa plaque. */
    private Vehicle findOrCreateCar(SlotReservation reservation, Garage garage, Client client) {
        if (reservation.getRegistrationNumber() == null || reservation.getRegistrationNumber().isBlank()) {
            return null;
        }
        java.util.Optional<Vehicle> existingVehicle = vehicleService.findByGarageAndPlate(garage.getId(), reservation.getRegistrationNumber());
        if (existingVehicle.isPresent()) {
            Vehicle found = existingVehicle.get();
            // Si la plaque appartient à un autre client, vérifier que l'email correspond
            if (found.getClient() != null && !found.getClient().getId().equals(client.getId())) {
                String vehicleClientEmail = found.getClient().getEmail();
                String reservationEmail = reservation.getEmail();
                if (vehicleClientEmail == null || reservationEmail == null
                        || !vehicleClientEmail.equalsIgnoreCase(reservationEmail)) {
                    throw new com.monpetitatelier.exception.ConflictException(
                            "Cette plaque est déjà enregistrée avec un autre compte. Veuillez utiliser l'adresse email associée à ce véhicule.");
                }
            }
            return found;
        }
        Vehicle newVehicle = Vehicle.builder()
                .registrationNumber(reservation.getRegistrationNumber())
                .brand(reservation.getVehicleBrand())
                .model(reservation.getVehicleModel())
                .client(client)
                .garage(garage)
                .build();
        return vehicleService.createVehicle(garage.getId(), newVehicle);
    }

    /**
     * Vélo d'une réservation chez un atelier vélo : pas de plaque, on retrouve le vélo par son
     * numéro de série s'il a été donné, sinon on le crée dès qu'on a une marque, un numéro ou un
     * type. Un numéro de série connu sous un autre client n'est pas rattaché à ce client-ci : le
     * rendez-vous part sans vélo, le garage le complétera.
     */
    private Vehicle findOrCreateBike(SlotReservation reservation, Garage garage, Client client) {
        boolean hasSerial = reservation.getSerialNumber() != null && !reservation.getSerialNumber().isBlank();
        boolean hasBrand = reservation.getVehicleBrand() != null && !reservation.getVehicleBrand().isBlank();
        if (!hasSerial && !hasBrand && reservation.getBikeType() == null) {
            return null;
        }
        if (hasSerial) {
            java.util.Optional<Vehicle> known = vehicleService.findByGarageAndSerial(garage.getId(), reservation.getSerialNumber());
            if (known.isPresent()) {
                Vehicle found = known.get();
                boolean sameClient = found.getClient() != null && found.getClient().getId().equals(client.getId());
                return sameClient ? found : null;
            }
        }
        Vehicle newBike = Vehicle.builder()
                .vehicleType(com.monpetitatelier.entity.enums.VehicleType.CYCLE)
                .serialNumber(hasSerial ? reservation.getSerialNumber().trim() : null)
                .bikeType(reservation.getBikeType())
                .brand(reservation.getVehicleBrand())
                .model(reservation.getVehicleModel())
                .client(client)
                .garage(garage)
                .build();
        return vehicleService.createVehicle(garage.getId(), newBike);
    }

    /**
     * Resend OTP for an existing session.
     */
    @PostMapping("/garages/{slug}/resend-otp")
    @Transactional
    public ResponseEntity<Void> resendOtp(@PathVariable String slug,
                                           @Valid @RequestBody ResendOtpRequest request) {
        Garage garage = resolveBookableGarage(slug);
        slotReservationService.resendOtp(request.getSessionToken(), garage.getName());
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

    private Client findOrCreateClient(SlotReservation reservation, Garage garage) {
        // createClient renvoie la fiche de cet atelier si l'e-mail y est déjà connu, sinon en crée
        // une — reliée au compte portail existant si la personne est cliente d'un autre atelier.
        Client newClient = Client.builder()
                .firstName(reservation.getFirstName())
                .lastName(reservation.getLastName())
                .email(reservation.getEmail())
                .phone(reservation.getPhone())
                .build();
        return clientService.createClient(garage.getId(), newClient, false).client();
    }

    private void handleClientAuthentication(Client client, Appointment appointment, Garage garage) {
        if (client.getEmail() == null || client.getEmail().isBlank()) {
            return;
        }

        boolean consentUpdated = false;
        if (client.getConsentDate() == null) {
            client.setConsentDate(java.time.LocalDateTime.now());
            consentUpdated = true;
        }

        if (client.getUser() != null) {
            if (consentUpdated) clientRepository.save(client);
            // Send confirmation to existing client
            try {
                emailService.sendBookingEmail(appointment, magicLinkService.createAppointmentAccessLink(appointment));
            } catch (Exception e) { log.warn("[PUBLIC] Action non-bloquante (notification/email) en échec: {}", e.getMessage()); }
            sendSmsConfirmationIfEnabled(client, appointment, garage);
            return;
        }

        java.util.Optional<User> existingUser = userRepository.findByEmail(client.getEmail());
        if (existingUser.isPresent()) {
            client.setUser(existingUser.get());
            clientRepository.save(client);
            // Email de confirmation manquant dans ce cas — ajouté
            try {
                emailService.sendBookingEmail(appointment, magicLinkService.createAppointmentAccessLink(appointment));
            } catch (Exception ex) {
                log.warn("Failed to send confirmation email for {}", LogMask.email(client.getEmail()), ex);
            }
            sendSmsConfirmationIfEnabled(client, appointment, garage);
            return;
        }

        // Create new user account
        User newUser = User.builder()
                .email(client.getEmail())
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .firstName(client.getFirstName())
                .lastName(client.getLastName())
                .phone(client.getPhone())
                .role(UserRole.CLIENT)
                .enabled(true)
                .build();

        User savedUser = userRepository.save(newUser);
        client.setUser(savedUser);
        clientRepository.save(client);

        // Pas d'e-mail de bienvenue séparé : l'e-mail de réservation porte un lien qui ouvre l'espace
        // client sans mot de passe. Un nouveau client recevait trois e-mails en trente secondes.

        try {
            emailService.sendBookingEmail(appointment, magicLinkService.createAppointmentAccessLink(appointment));
        } catch (Exception ex) {
            log.warn("Failed to send appointment confirmation email for {}", LogMask.email(client.getEmail()), ex);
        }

        sendSmsConfirmationIfEnabled(client, appointment, garage);
    }

    private void sendSmsConfirmationIfEnabled(Client client, Appointment appointment, Garage garage) {
        // Logique centralisée dans SmsService (gating paramètres + présence du numéro + message).
        try {
            smsService.sendAppointmentConfirmation(appointment);
        } catch (Exception ex) {
            log.warn("[SMS] Échec confirmation RDV → client={}", client.getId(), ex);
        }
    }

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
                .vehicleInfo(appointment.getVehicle() != null
                        ? appointment.getVehicle().getDisplayLabel()
                        : null)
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
