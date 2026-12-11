package com.monpetitatelier.controller;

import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.dto.request.CreateGarageRequest;
import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.entity.EmailQueue;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.repository.EmailQueueRepository;
import com.monpetitatelier.entity.GarageModuleEntity;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentMessageRepository;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.AuditLogRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.NotificationRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.repository.VerificationTokenRepository;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.AuthService;
import com.monpetitatelier.service.DatabaseResetService;
import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class AdminController {

    private final UserRepository userRepository;
    private final GarageRepository garageRepository;
    private final PasswordEncoder passwordEncoder;
    private final WorkshopCreationRequestRepository workshopCreationRequestRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final NotificationRepository notificationRepository;
    private final AppointmentMessageRepository appointmentMessageRepository;
    private final ClientRepository clientRepository;
    private final AuthService authService;
    private final com.monpetitatelier.service.VerificationTokenService verificationTokenService;
    private final com.monpetitatelier.service.EmailService emailService;
    private final com.monpetitatelier.service.ClientService clientService;
    private final com.monpetitatelier.service.VehicleService vehicleService;
    private final com.monpetitatelier.repository.VehicleRepository vehicleRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditLogRepository auditLogRepository;
    private final DatabaseResetService databaseResetService;
    private final EmailQueueRepository emailQueueRepository;
    private final com.monpetitatelier.service.GdprService gdprService;
    private final com.monpetitatelier.service.AuditLogService auditLogService;
    private final GarageModuleService garageModuleService;
    private final com.monpetitatelier.service.GarageForceDeleteService garageForceDeleteService;
    private final com.monpetitatelier.service.ImpersonationService impersonationService;

    @Value("${app.features.db-reset-enabled:false}")
    private boolean dbResetEnabled;

    @Value("${app.admin.db-reset-password:}")
    private String dbResetPassword;

    /**
     * Remet à zéro toute la base de données et réinjecte les données de test.
     * Désactivé par défaut — requiert APP_FEATURES_DB_RESET_ENABLED=true + mot de passe de confirmation.
     */
    @PostMapping("/reset-database")
    @Transactional
    public ResponseEntity<Map<String, Object>> resetDatabase(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest request) {

        if (!dbResetEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Database reset is disabled in this environment. Set APP_FEATURES_DB_RESET_ENABLED=true to enable."));
        }

        String confirmation = body.getOrDefault("confirmationPassword", "");
        if (dbResetPassword.isBlank() || !dbResetPassword.equals(confirmation)) {
            String ip = resolveIp(request);
            String actor = principal != null ? principal.getUsername() : "unknown";
            log.warn("[ADMIN] DB reset refused — wrong password. actor={} ip={}", actor, ip);
            auditLogService.logAnonymous("ADMIN:DB_RESET_REFUSED", "Database", null,
                    "actor=" + actor + " ip=" + ip);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Invalid confirmation password."));
        }

        String actor = principal != null ? principal.getUsername() : "unknown";
        String ip = resolveIp(request);
        log.warn("[ADMIN] Full database reset triggered by {} from {}", actor, ip);
        auditLogService.log(null, actor, "ADMIN:DB_RESET", "Database", null,
                "Full database reset from IP: " + ip);

        databaseResetService.resetAndReseed();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "Base de données réinitialisée avec les données de test.");
        result.put("timestamp", java.time.LocalDateTime.now().toString());
        result.put("triggeredBy", actor);
        return ResponseEntity.ok(result);
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr();
    }

    @GetMapping("/users")
    public ResponseEntity<List<Map<String, Object>>> listUsers() {
        List<User> users = userRepository.findAll();
        return ResponseEntity.ok(users.stream().map(this::mapUser).collect(Collectors.toList()));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> getUser(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return ResponseEntity.ok(mapUser(user));
    }

    @PostMapping("/users")
    @Transactional
    public ResponseEntity<Map<String, Object>> createUser(@RequestBody Map<String, String> request) {
        User user = User.builder()
                .email(request.get("email"))
                .password(passwordEncoder.encode(request.get("password")))
                .firstName(request.get("firstName"))
                .lastName(request.get("lastName"))
                .phone(request.getOrDefault("phone", null))
                .role(UserRole.valueOf(request.getOrDefault("role", "GARAGE_OWNER")))
                .enabled(true)
                .build();

        if (request.containsKey("garageId") && request.get("garageId") != null) {
            Garage garage = garageRepository.findById(UUID.fromString(request.get("garageId")))
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", request.get("garageId")));
            user.setGarage(garage);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapUser(saved));
    }

    @PutMapping("/users/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateUser(@PathVariable UUID id, @RequestBody Map<String, String> request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (request.containsKey("firstName")) user.setFirstName(request.get("firstName"));
        if (request.containsKey("lastName")) user.setLastName(request.get("lastName"));
        if (request.containsKey("phone")) user.setPhone(request.get("phone"));
        if (request.containsKey("email")) user.setEmail(request.get("email"));
        if (request.containsKey("role")) user.setRole(UserRole.valueOf(request.get("role")));
        if (request.containsKey("password") && request.get("password") != null && !request.get("password").isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.get("password")));
        }
        if (request.containsKey("garageId") && request.get("garageId") != null && !request.get("garageId").isEmpty()) {
            Garage garage = garageRepository.findById(UUID.fromString(request.get("garageId")))
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", request.get("garageId")));
            user.setGarage(garage);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.ok(mapUser(saved));
    }

    @PatchMapping("/users/{id}/toggle-status")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleUserStatus(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        user.setEnabled(!user.isEnabled());
        User saved = userRepository.save(user);
        return ResponseEntity.ok(mapUser(saved));
    }

    /**
     * Ouvre une session « voir en tant que » sur un utilisateur, pour reproduire un bug tel qu'il
     * le vit. Renvoie un jeton court et non renouvelable ; les envois vers le client et les
     * suppressions restent bloqués pendant toute la session
     * ({@code ImpersonationGuardInterceptor}), et chaque écriture est journalisée.
     */
    @PostMapping("/impersonate/{userId}")
    public ResponseEntity<com.monpetitatelier.dto.response.AuthResponse> impersonate(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserDetails principal,
            jakarta.servlet.http.HttpServletResponse httpResponse) {
        User actor = authService.getCurrentUser(principal.getUsername());
        com.monpetitatelier.dto.response.AuthResponse response = impersonationService.impersonate(userId, actor);

        // Le cookie httpOnly doit suivre le jeton, sinon une requête envoyée sans en-tête
        // Authorization repartirait sur l'ancienne session admin.
        writeCookie(httpResponse, "jwt", response.getToken(), "/api",
                impersonationService.getImpersonationTtlSeconds());
        // Pendant l'observation, le navigateur ne conserve aucune donnée d'authentification admin :
        // sans cela, un appel à /auth/refresh rendrait un jeton admin frais et l'on sortirait de la
        // session sans que rien ne le trace.
        writeCookie(httpResponse, "refresh_token", "", "/api/auth/refresh", 0);

        return ResponseEntity.ok(response);
    }

    /** Cookie d'authentification durci — mêmes attributs que ceux posés par {@code AuthController}. */
    private void writeCookie(jakarta.servlet.http.HttpServletResponse response, String name,
                             String value, String path, long maxAgeSeconds) {
        org.springframework.http.ResponseCookie cookie = org.springframework.http.ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAgeSeconds)
                .build();
        response.addHeader(org.springframework.http.HttpHeaders.SET_COOKIE, cookie.toString());
    }

    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        // Clean references that can block deletion due foreign keys
        verificationTokenRepository.deleteByUserId(id);
        notificationRepository.clearUserReference(id);
        appointmentMessageRepository.clearUserReference(id);
        clientRepository.clearUserReference(id);

        userRepository.delete(user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/garages")
    public ResponseEntity<List<Map<String, Object>>> listGarages() {
        List<Garage> garages = garageRepository.findAll();
        return ResponseEntity.ok(garages.stream().map(this::mapGarage).collect(Collectors.toList()));
    }

    @GetMapping("/garages/{id}")
    public ResponseEntity<Map<String, Object>> getGarage(@PathVariable UUID id) {
        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));
        return ResponseEntity.ok(mapGarageDetailed(garage));
    }

    @PostMapping("/garages")
    @Transactional
    public ResponseEntity<Map<String, Object>> createGarage(@Valid @RequestBody CreateGarageRequest request) {
        // Generate slug from name
        String slug = generateSlug(request.getName());

        // Check if slug already exists and make it unique if needed
        String finalSlug = slug;
        int counter = 1;
        while (garageRepository.findBySlug(finalSlug).isPresent()) {
            finalSlug = slug + "-" + counter;
            counter++;
        }

        Garage garage = Garage.builder()
                .name(request.getName())
                .slug(finalSlug)
                .addressLine1(request.getAddressLine1())
                .addressLine2(request.getAddressLine2())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .phone(request.getPhone())
                .email(request.getEmail())
                .siret(request.getSiret())
                .garageType(request.getGarageType() != null ? request.getGarageType() : GarageType.AUTO)
                .subscriptionPlan(request.getSubscriptionPlan())
                .description(request.getDescription())
                .logoUrl(request.getLogoUrl())
                .active(true)
                .build();

        Garage saved = garageRepository.save(garage);
        garageModuleService.initializeModulesForGarage(saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapGarageDetailed(saved));
    }

    @PutMapping("/garages/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateGarage(@PathVariable UUID id,
                                                             @Valid @RequestBody CreateGarageRequest request) {
        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));

        if (request.getName() != null) {
            garage.setName(request.getName());
            // Regenerate slug if name changed
            String newSlug = generateSlug(request.getName());
            if (!newSlug.equals(garage.getSlug())) {
                String finalSlug = newSlug;
                int counter = 1;
                while (garageRepository.findBySlug(finalSlug).isPresent() && !finalSlug.equals(garage.getSlug())) {
                    finalSlug = newSlug + "-" + counter;
                    counter++;
                }
                garage.setSlug(finalSlug);
            }
        }

        if (request.getAddressLine1() != null) garage.setAddressLine1(request.getAddressLine1());
        if (request.getAddressLine2() != null) garage.setAddressLine2(request.getAddressLine2());
        if (request.getZipCode() != null) garage.setZipCode(request.getZipCode());
        if (request.getCity() != null) garage.setCity(request.getCity());
        if (request.getPhone() != null) garage.setPhone(request.getPhone());
        if (request.getEmail() != null) garage.setEmail(request.getEmail());
        if (request.getSiret() != null) garage.setSiret(request.getSiret());
        if (request.getGarageType() != null) garage.setGarageType(request.getGarageType());
        if (request.getSubscriptionPlan() != null) garage.setSubscriptionPlan(request.getSubscriptionPlan());
        if (request.getDescription() != null) garage.setDescription(request.getDescription());
        if (request.getLogoUrl() != null) garage.setLogoUrl(request.getLogoUrl());

        Garage saved = garageRepository.save(garage);
        return ResponseEntity.ok(mapGarageDetailed(saved));
    }

    @PatchMapping("/garages/{id}/toggle-active")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleGarageStatus(@PathVariable UUID id) {
        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));
        garage.setActive(!garage.isActive());
        Garage saved = garageRepository.save(garage);
        return ResponseEntity.ok(mapGarage(saved));
    }

    @DeleteMapping("/garages/{id}")
    @Transactional
    public ResponseEntity<Void> deleteGarage(@PathVariable UUID id) {
        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));
        garageRepository.delete(garage);
        return ResponseEntity.noContent().build();
    }

    /**
     * Aperçu des données associées à un garage avant suppression forcée.
     */
    @GetMapping("/garages/{id}/deletion-summary")
    public ResponseEntity<Map<String, Object>> getGarageDeletionSummary(@PathVariable UUID id) {
        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("garageId", garage.getId());
        body.put("garageName", garage.getName());
        body.put("active", garage.isActive());
        body.put("counts", garageForceDeleteService.countAssociatedData(id));
        return ResponseEntity.ok(body);
    }

    /**
     * Suppression forcée d'un garage et de toutes ses données associées.
     * Sécurité : exige la saisie exacte du nom du garage dans {@code confirmationName}.
     */
    @PostMapping("/garages/{id}/force-delete")
    @Transactional
    public ResponseEntity<Map<String, Object>> forceDeleteGarage(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails principal,
            HttpServletRequest request) {

        Garage garage = garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));

        String garageName = garage.getName();
        String confirmation = body.getOrDefault("confirmationName", "").trim();
        if (garageName == null || !garageName.equals(confirmation)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Le nom de confirmation ne correspond pas au nom du garage."));
        }

        String actor = principal != null ? principal.getUsername() : "unknown";
        String ip = resolveIp(request);
        log.warn("[ADMIN] Suppression forcée du garage '{}' ({}) déclenchée par {} depuis {}",
                garageName, id, actor, ip);

        Map<String, Object> deleted = garageForceDeleteService.forceDeleteGarage(id);

        auditLogService.log(null, actor, "ADMIN:GARAGE_FORCE_DELETE", "Garage", id.toString(),
                "Suppression forcée du garage '" + garageName + "' depuis IP: " + ip + " — " + deleted);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("garageId", id);
        result.put("garageName", garageName);
        result.put("deleted", deleted);
        return ResponseEntity.ok(result);
    }



    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getPlatformStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        // Garages
        long totalGarages = garageRepository.count();
        long activeGarages = garageRepository.findAll().stream().filter(Garage::isActive).count();
        stats.put("totalGarages", totalGarages);
        stats.put("activeGarages", activeGarages);

        // Users by role
        List<User> allUsers = userRepository.findAll();
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (UserRole role : UserRole.values()) {
            usersByRole.put(role.name(), allUsers.stream().filter(u -> u.getRole() == role).count());
        }
        stats.put("totalUsers", (long) allUsers.size());
        stats.put("usersByRole", usersByRole);

        // Clients
        stats.put("totalClients", clientRepository.count());

        // Repair orders
        stats.put("totalRepairOrders", repairOrderRepository.count());

        // Quotes
        stats.put("totalQuotes", quoteRepository.count());

        // Invoices
        stats.put("totalInvoices", invoiceRepository.count());

        // Appointments
        stats.put("totalAppointments", appointmentRepository.count());

        // Workshop requests
        long pendingRequests = workshopCreationRequestRepository.findAll().stream()
                .filter(r -> r.getStatus() == WorkshopRequestStatus.PENDING).count();
        stats.put("pendingWorkshopRequests", pendingRequests);

        // Recent audit logs (last 10)
        List<AuditLog> recentLogs = auditLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(0, 10, Sort.by("createdAt").descending())).getContent();
        List<Map<String, Object>> logsMapped = recentLogs.stream().map(log -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", log.getId());
            m.put("userEmail", log.getUserEmail());
            m.put("action", log.getAction());
            m.put("entityType", log.getEntityType());
            m.put("detail", log.getDetail());
            m.put("ipAddress", log.getIpAddress());
            m.put("createdAt", log.getCreatedAt());
            return m;
        }).toList();
        stats.put("recentAuditLogs", logsMapped);

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/workshop-requests")
    public ResponseEntity<List<Map<String, Object>>> listWorkshopRequests(
            @RequestParam(required = false) WorkshopRequestStatus status) {
        List<WorkshopCreationRequest> requests = status != null
                ? workshopCreationRequestRepository.findByStatusOrderByCreatedAtDesc(status)
                : workshopCreationRequestRepository.findAll().stream()
                    .sorted(Comparator.comparing(WorkshopCreationRequest::getCreatedAt).reversed())
                    .toList();
        return ResponseEntity.ok(requests.stream().map(this::mapWorkshopRequest).toList());
    }

    @PatchMapping("/workshop-requests/{id}/status")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateWorkshopRequestStatus(@PathVariable UUID id,
                                                                           @RequestBody Map<String, String> request) {
        WorkshopCreationRequest workshopRequest = workshopCreationRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("WorkshopCreationRequest", "id", id));

        WorkshopRequestStatus previousStatus = workshopRequest.getStatus();
        String statusRaw = request.getOrDefault("status", "PENDING");
        WorkshopRequestStatus newStatus = WorkshopRequestStatus.valueOf(statusRaw);

        workshopRequest.setStatus(newStatus);
        workshopRequest.setAdminNote(request.getOrDefault("adminNote", workshopRequest.getAdminNote()));

        UUID createdGarageId = null;
        UUID createdUserId = null;
        boolean firstConnectionEmailSent = false;

        if (newStatus == WorkshopRequestStatus.APPROVED && previousStatus != WorkshopRequestStatus.APPROVED) {
            // Un compte existant (gérant d'un autre atelier, client, admin) ne doit jamais être
            // déplacé dans l'atelier demandé : n'importe qui peut remplir le formulaire avec son adresse.
            if (workshopRequest.getEmail() != null
                    && userRepository.existsByEmailIgnoreCase(workshopRequest.getEmail().trim())) {
                throw new ConflictException("Un compte existe déjà avec l'adresse " + workshopRequest.getEmail()
                        + ". Demandez à l'atelier une autre adresse, ou créez l'atelier à la main.");
            }
            Garage createdGarage = createGarageFromWorkshopRequest(workshopRequest);
            garageModuleService.initializeModulesForGarage(createdGarage);
            createdGarageId = createdGarage.getId();

            User ownerUser = createOwnerFromWorkshopRequest(workshopRequest, createdGarage);
            createdUserId = ownerUser.getId();

            // Jeton et e-mail dans la transaction de la validation : relu par adresse dans une
            // transaction séparée, le compte tout juste créé serait introuvable et l'e-mail ne
            // partirait pas. Un envoi en échec reste dans la file d'e-mails, qui le rejoue.
            com.monpetitatelier.entity.VerificationToken token = verificationTokenService.createToken(
                    ownerUser, com.monpetitatelier.entity.enums.TokenType.FIRST_CONNECTION, 24);
            try {
                emailService.sendFirstConnectionEmail(ownerUser.getEmail(), ownerUser.getFirstName(), token.getToken());
                firstConnectionEmailSent = true;
            } catch (Exception e) {
                firstConnectionEmailSent = false;
                log.warn("[ADMIN] Email de première connexion non envoyé pour {}: {}", LogMask.email(ownerUser.getEmail()), e.getMessage());
            }
        }

        WorkshopCreationRequest saved = workshopCreationRequestRepository.save(workshopRequest);
        Map<String, Object> response = mapWorkshopRequest(saved);
        response.put("createdGarageId", createdGarageId);
        response.put("createdOwnerUserId", createdUserId);
        response.put("firstConnectionEmailSent", firstConnectionEmailSent);
        return ResponseEntity.ok(response);
    }


    private Garage createGarageFromWorkshopRequest(WorkshopCreationRequest workshopRequest) {
        Optional<Garage> existingGarage = garageRepository.findAll().stream()
                .filter(g -> Objects.equals(g.getName(), workshopRequest.getWorkshopName()))
                .filter(g -> Objects.equals(g.getEmail(), workshopRequest.getEmail()))
                .findFirst();
        if (existingGarage.isPresent()) {
            return existingGarage.get();
        }

        String baseSlug = generateSlug(workshopRequest.getWorkshopName());
        String finalSlug = baseSlug;
        int counter = 1;
        while (garageRepository.findBySlug(finalSlug).isPresent()) {
            finalSlug = baseSlug + "-" + counter;
            counter++;
        }

        Garage garage = Garage.builder()
                .name(workshopRequest.getWorkshopName())
                .slug(finalSlug)
                .city(workshopRequest.getCity())
                .phone(workshopRequest.getPhone())
                .email(workshopRequest.getEmail())
                .description(workshopRequest.getMessage())
                .garageType(workshopRequest.getGarageType() != null ? workshopRequest.getGarageType() : GarageType.AUTO)
                .subscriptionPlan("STARTER")
                .active(true)
                .build();

        return garageRepository.save(garage);
    }

    private User createOwnerFromWorkshopRequest(WorkshopCreationRequest workshopRequest, Garage garage) {
        User owner = User.builder()
                .email(workshopRequest.getEmail().trim())
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .firstName(workshopRequest.getContactFirstName())
                .lastName(workshopRequest.getContactLastName())
                .phone(workshopRequest.getPhone())
                .role(UserRole.GARAGE_OWNER)
                .garage(garage)
                .enabled(true)
                .build();

        return userRepository.save(owner);
    }

    private String generateSlug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD);
        String slug = normalized.replaceAll("\\p{M}", ""); // Remove accents
        slug = slug.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "") // Remove special characters
                .replaceAll("\\s+", "-") // Replace spaces with hyphens
                .replaceAll("-+", "-") // Replace multiple hyphens with single
                .replaceAll("^-|-$", ""); // Remove leading/trailing hyphens
        return slug;
    }

    private Map<String, Object> mapGarage(Garage g) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", g.getId());
        map.put("name", g.getName());
        map.put("siret", g.getSiret());
        map.put("zipCode", g.getZipCode());
        map.put("email", g.getEmail());
        map.put("phone", g.getPhone());
        map.put("addressLine1", g.getAddressLine1());
        map.put("addressLine2", g.getAddressLine2());
        map.put("description", g.getDescription());
        map.put("slug", g.getSlug());
        map.put("city", g.getCity());
        map.put("active", g.isActive());
        map.put("garageType", g.getGarageType() != null ? g.getGarageType().name() : "AUTO");
        map.put("subscriptionPlan", g.getSubscriptionPlan());
        map.put("createdAt", g.getCreatedAt());
        return map;
    }

    private Map<String, Object> mapGarageDetailed(Garage g) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", g.getId());
        map.put("name", g.getName());
        map.put("slug", g.getSlug());
        map.put("addressLine1", g.getAddressLine1());
        map.put("addressLine2", g.getAddressLine2());
        map.put("zipCode", g.getZipCode());
        map.put("city", g.getCity());
        map.put("phone", g.getPhone());
        map.put("email", g.getEmail());
        map.put("siret", g.getSiret());
        map.put("garageType", g.getGarageType() != null ? g.getGarageType().name() : "AUTO");
        map.put("subscriptionPlan", g.getSubscriptionPlan());
        map.put("description", g.getDescription());
        map.put("logoUrl", g.getLogoUrl());
        map.put("active", g.isActive());
        map.put("activeModules", garageModuleService.getEnabledModules(g.getId()).stream()
                .map(GarageModule::name).toList());
        map.put("createdAt", g.getCreatedAt());
        map.put("updatedAt", g.getUpdatedAt());
        return map;
    }



    private Map<String, Object> mapWorkshopRequest(WorkshopCreationRequest r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("workshopName", r.getWorkshopName());
        map.put("contactFirstName", r.getContactFirstName());
        map.put("contactLastName", r.getContactLastName());
        map.put("email", r.getEmail());
        map.put("phone", r.getPhone());
        map.put("city", r.getCity());
        map.put("message", r.getMessage());
        map.put("garageType", r.getGarageType() != null ? r.getGarageType().name() : GarageType.AUTO.name());
        map.put("status", r.getStatus().name());
        map.put("adminNote", r.getAdminNote());
        map.put("createdAt", r.getCreatedAt());
        return map;
    }
    private Map<String, Object> mapUser(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("email", user.getEmail());
        map.put("firstName", user.getFirstName());
        map.put("lastName", user.getLastName());
        map.put("phone", user.getPhone());
        map.put("role", user.getRole().name());
        map.put("enabled", user.isEnabled());
        map.put("garageId", user.getGarage() != null ? user.getGarage().getId() : null);
        map.put("garageName", user.getGarage() != null ? user.getGarage().getName() : null);
        map.put("createdAt", user.getCreatedAt());
        return map;
    }

    // ---- Active clients & vehicles (back-office management) ----

    @GetMapping("/garages/{garageId}/clients")
    public ResponseEntity<List<Map<String, Object>>> getActiveClients(@PathVariable UUID garageId) {
        List<Map<String, Object>> list = clientRepository.findByGarageId(garageId).stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("firstName", c.getFirstName());
                    m.put("lastName", c.getLastName());
                    m.put("email", c.getEmail());
                    m.put("phone", c.getPhone());
                    m.put("city", c.getCity());
                    m.put("createdAt", c.getCreatedAt());
                    return m;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/garages/{garageId}/vehicles")
    public ResponseEntity<List<Map<String, Object>>> getActiveVehicles(@PathVariable UUID garageId) {
        List<Map<String, Object>> list = vehicleRepository.findByGarageId(garageId).stream()
                .map(v -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", v.getId());
                    m.put("registrationNumber", v.getRegistrationNumber());
                    m.put("brand", v.getBrand());
                    m.put("model", v.getModel());
                    m.put("clientFullName", v.getClient() != null
                            ? v.getClient().getFirstName() + " " + v.getClient().getLastName() : null);
                    m.put("createdAt", v.getCreatedAt());
                    return m;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    // ---- Archive management ----

    @GetMapping("/garages/{garageId}/clients/archived")
    public ResponseEntity<List<Map<String, Object>>> getArchivedClients(@PathVariable UUID garageId) {
        List<Map<String, Object>> list = clientRepository.findArchivedByGarageId(garageId).stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("firstName", c.getFirstName());
                    m.put("lastName", c.getLastName());
                    m.put("email", c.getEmail());
                    m.put("phone", c.getPhone());
                    m.put("city", c.getCity());
                    m.put("archivedAt", c.getArchivedAt());
                    return m;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @DeleteMapping("/garages/{garageId}/clients/{id}")
    @Transactional
    public ResponseEntity<Void> hardDeleteClient(@PathVariable UUID garageId, @PathVariable UUID id) {
        gdprService.anonymizeClient(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/garages/{garageId}/clients/{id}/restore")
    @Transactional
    public ResponseEntity<Void> restoreClient(@PathVariable UUID garageId, @PathVariable UUID id) {
        clientService.restoreClient(id, garageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/garages/{garageId}/vehicles/archived")
    public ResponseEntity<List<Map<String, Object>>> getArchivedVehicles(@PathVariable UUID garageId) {
        List<Map<String, Object>> list = vehicleRepository.findArchivedByGarageId(garageId).stream()
                .map(v -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", v.getId());
                    m.put("registrationNumber", v.getRegistrationNumber());
                    m.put("brand", v.getBrand());
                    m.put("model", v.getModel());
                    m.put("clientFullName", v.getClient() != null ? v.getClient().getFirstName() + " " + v.getClient().getLastName() : null);
                    m.put("archivedAt", v.getArchivedAt());
                    return m;
                }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @DeleteMapping("/garages/{garageId}/vehicles/{id}")
    @Transactional
    public ResponseEntity<Void> hardDeleteVehicle(@PathVariable UUID garageId, @PathVariable UUID id) {
        vehicleService.hardDeleteVehicle(id, garageId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/garages/{garageId}/vehicles/{id}/restore")
    @Transactional
    public ResponseEntity<Void> restoreVehicle(@PathVariable UUID garageId, @PathVariable UUID id) {
        vehicleService.restoreVehicle(id, garageId);
        return ResponseEntity.noContent().build();
    }

    // ── Module management ─────────────────────────────────────────────────

    @GetMapping("/garages/{garageId}/modules")
    public ResponseEntity<List<Map<String, Object>>> getGarageModules(@PathVariable UUID garageId) {
        garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        List<GarageModuleEntity> modules = garageModuleService.getAllModules(garageId);
        List<Map<String, Object>> result = modules.stream().map(m -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("module", m.getModule().name());
            map.put("enabled", m.isEnabled());
            map.put("enabledAt", m.getEnabledAt());
            return map;
        }).toList();

        // Ensure all possible modules are represented
        for (GarageModule module : GarageModule.values()) {
            boolean found = result.stream().anyMatch(m -> module.name().equals(m.get("module")));
            if (!found) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("module", module.name());
                map.put("enabled", false);
                map.put("enabledAt", null);
                result = new java.util.ArrayList<>(result);
                result.add(map);
            }
        }
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/garages/{garageId}/modules/{module}")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleGarageModule(
            @PathVariable UUID garageId,
            @PathVariable String module,
            @RequestBody Map<String, Boolean> body) {
        garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        GarageModule garageModule = GarageModule.valueOf(module.toUpperCase());
        boolean enabled = body.getOrDefault("enabled", true);
        garageModuleService.toggleModule(garageId, garageModule, enabled);
        // Sans garage_id : le journal d'activité de l'atelier ne montre pas les gestes de l'équipe.
        auditLogService.logCurrentUser("ADMIN:GARAGE_MODULE_CHANGED", "Garage", garageId.toString(),
                (garageModule == GarageModule.BOOKING ? "Agenda" : "Devis et factures") + (enabled ? " activé" : " coupé"));
        return ResponseEntity.ok(Map.of("module", garageModule.name(), "enabled", enabled));
    }

    // ── Communications: Email log ───────────────────────────────────────────

    /** Last 200 email queue entries across all garages */
    @GetMapping("/email-log")
    public ResponseEntity<List<Map<String, Object>>> getEmailLog() {
        List<EmailQueue> entries = emailQueueRepository.findAll(
                org.springframework.data.domain.PageRequest.of(0, 200,
                        org.springframework.data.domain.Sort.by("createdAt").descending())
        ).getContent();

        Map<UUID, String> garageNames = new java.util.HashMap<>();
        garageRepository.findAll().forEach(g -> garageNames.put(g.getId(), g.getName()));

        List<Map<String, Object>> result = entries.stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("garageId", e.getGarageId());
            m.put("garageName", e.getGarageId() != null ? garageNames.getOrDefault(e.getGarageId(), "—") : "Système");
            m.put("recipient", e.getRecipient());
            m.put("subject", e.getSubject());
            m.put("status", e.getStatus().name());
            m.put("attempts", e.getAttempts());
            m.put("sentAt", e.getSentAt());
            m.put("createdAt", e.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }

    /** Monthly email counter per garage for the last 6 months */
    @GetMapping("/email-stats")
    public ResponseEntity<List<Map<String, Object>>> getEmailStats() {
        List<Garage> garages = garageRepository.findAll();
        List<EmailQueue> all = emailQueueRepository.findAll();
        java.time.LocalDateTime sixMonthsAgo = java.time.LocalDateTime.now().minusMonths(6);

        List<Map<String, Object>> result = garages.stream().map(g -> {
            List<EmailQueue> garageEmails = all.stream()
                    .filter(e -> g.getId().equals(e.getGarageId()))
                    .filter(e -> e.getCreatedAt() != null && e.getCreatedAt().isAfter(sixMonthsAgo))
                    .collect(Collectors.toList());

            // Count per month (key: YYYY-MM)
            Map<String, Long> perMonth = garageEmails.stream().collect(
                Collectors.groupingBy(
                    e -> e.getCreatedAt().getYear() + "-" + String.format("%02d", e.getCreatedAt().getMonthValue()),
                    Collectors.counting()
                )
            );
            long sentCount = garageEmails.stream().filter(e -> "SENT".equals(e.getStatus().name())).count();
            long failedCount = garageEmails.stream().filter(e -> "FAILED".equals(e.getStatus().name())).count();

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("garageId", g.getId());
            m.put("garageName", g.getName());
            m.put("totalLast6Months", garageEmails.size());
            m.put("sent", sentCount);
            m.put("failed", failedCount);
            m.put("perMonth", perMonth);
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(result);
    }
}
