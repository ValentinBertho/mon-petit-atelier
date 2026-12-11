package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.*;
import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.dto.response.MfaSetupResponse;
import com.monpetitatelier.dto.response.TokenValidationResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.service.AdminMfaService;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.AuthService;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.service.SseTokenService;
import com.monpetitatelier.service.TokenBlacklistService;
import org.springframework.security.core.userdetails.UserDetailsService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final ClientRepository clientRepository;
    private final AuditLogService auditLogService;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final SseTokenService sseTokenService;
    private final UserDetailsService userDetailsService;
    private final GarageModuleService garageModuleService;
    private final com.monpetitatelier.service.ImpersonationService impersonationService;
    private final AdminMfaService adminMfaService;
    private final com.monpetitatelier.service.DemoSandboxService demoSandboxService;
    private final com.monpetitatelier.repository.GarageRepository garageRepository;

    /**
     * Public self-registration. The role is NEVER taken from the request body: this endpoint is
     * unauthenticated, so honouring a caller-supplied role would let anyone mint an ADMIN account.
     * Staff accounts are created by an admin (/admin/users) or by a garage owner (/mechanics).
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(
                request.getEmail(),
                request.getPassword(),
                request.getFirstName(),
                request.getLastName(),
                request.getPhone(),
                UserRole.CLIENT
        );

        Map<String, String> tokens = authService.login(request.getEmail(), request.getPassword());

        AuthResponse response = AuthResponse.builder()
                .token(tokens.get("token"))
                .refreshToken(tokens.get("refreshToken"))
                .email(user.getEmail())
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .activeModules(resolveActiveModules(user))
                .garageType(resolveGarageType(user))
                .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Le bouton « Essayer sans inscription » de la landing ne s'affiche que si la fonction est ouverte. */
    @GetMapping("/demo")
    public ResponseEntity<Map<String, Object>> demoStatus() {
        return ResponseEntity.ok(Map.of("enabled", demoSandboxService.isEnabled()));
    }

    /**
     * Crée un atelier d'essai (copie du garage ou de l'atelier vélo de démonstration, selon
     * {@code garageType}) et y ouvre une session de gérant. Corps facultatif : sans lui, garage
     * auto. 429 si la fonction est coupée ou qu'une limite est atteinte.
     */
    @PostMapping("/demo")
    public ResponseEntity<?> startDemo(@RequestBody(required = false) com.monpetitatelier.dto.request.DemoSandboxRequest body,
                                       HttpServletRequest request, HttpServletResponse httpResponse) {
        boolean bike = body != null && body.isBike();
        User owner;
        try {
            owner = demoSandboxService.create(com.monpetitatelier.security.RateLimitingFilter.resolveIp(request), bike);
        } catch (com.monpetitatelier.service.DemoSandboxService.UnavailableException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", e.getMessage()));
        }
        Map<String, String> tokens = authService.issueTokens(UserPrincipal.create(owner));
        auditLogService.log(owner.getGarage().getId(), owner.getId(), owner.getEmail(),
                "AUTH:DEMO_SANDBOX_STARTED", "Garage", owner.getGarage().getId().toString(),
                bike ? "Atelier vélo d'essai ouvert depuis la landing" : "Atelier d'essai ouvert depuis la landing");
        AuthResponse response = openSession(owner, tokens, httpResponse);
        response.setTrialToken(demoSandboxService.trialToken(owner.getGarage().getId()));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletResponse httpResponse) {
        UserPrincipal principal;
        try {
            principal = authService.authenticate(request.getEmail(), request.getPassword());
        } catch (Exception ex) {
            auditLogService.logAnonymous("AUTH:LOGIN_FAILED", "User", null,
                    "email=" + request.getEmail() + " reason=" + ex.getMessage());
            throw ex;
        }
        User user = authService.getCurrentUser(request.getEmail());

        // Administrateurs : le mot de passe seul n'ouvre pas de session.
        if (adminMfaService.isRequiredFor(user)) {
            auditLogService.log(user.getId(), user.getEmail(),
                    "AUTH:MFA_CHALLENGE", "User", user.getId().toString(),
                    user.isTotpEnabled() ? "Code demandé" : "Association de l'application demandée");
            return ResponseEntity.ok(AuthResponse.builder()
                    .email(user.getEmail())
                    .mfaRequired(true)
                    .mfaSetupRequired(!user.isTotpEnabled())
                    .mfaToken(adminMfaService.issueChallenge(user))
                    .build());
        }

        Map<String, String> tokens = authService.issueTokens(principal);
        authService.recordSuccessfulLogin(request.getEmail());
        auditLogService.log(user.getId(), user.getEmail(),
                "AUTH:LOGIN_SUCCESS", "User", user.getId().toString(),
                "Role: " + user.getRole().name());
        return ResponseEntity.ok(openSession(user, tokens, httpResponse));
    }

    /** Première connexion d'un admin : génère le secret et le QR code à scanner. */
    @PostMapping("/mfa/setup")
    public ResponseEntity<MfaSetupResponse> setupMfa(@Valid @RequestBody MfaSetupRequest request) {
        return ResponseEntity.ok(adminMfaService.startEnrollment(request.getMfaToken()));
    }

    /** Second facteur : un code valide ouvre la session, comme {@code /auth/login} pour les autres comptes. */
    @PostMapping("/mfa/verify")
    public ResponseEntity<AuthResponse> verifyMfa(@Valid @RequestBody MfaVerifyRequest request,
                                                  HttpServletResponse httpResponse) {
        AdminMfaService.Verification verification;
        try {
            verification = adminMfaService.verify(request.getMfaToken(), request.getCode());
        } catch (org.springframework.security.core.AuthenticationException ex) {
            String email = jwtTokenProvider.isMfaToken(request.getMfaToken())
                    ? jwtTokenProvider.getUsernameFromToken(request.getMfaToken()) : null;
            auditLogService.logAnonymous("AUTH:MFA_FAILED", "User", null,
                    "email=" + email + " reason=" + ex.getMessage());
            throw ex;
        }
        User user = verification.user();
        if (verification.enrolled()) {
            auditLogService.log(user.getId(), user.getEmail(), "AUTH:MFA_ENROLLED", "User",
                    user.getId().toString(), "Application d'authentification associée");
        }

        Map<String, String> tokens = authService.issueTokens(UserPrincipal.create(user));
        auditLogService.log(user.getId(), user.getEmail(),
                "AUTH:LOGIN_SUCCESS", "User", user.getId().toString(),
                "Role: " + user.getRole().name() + " — double authentification");
        return ResponseEntity.ok(openSession(user, tokens, httpResponse));
    }

    private AuthResponse openSession(User user, Map<String, String> tokens, HttpServletResponse httpResponse) {
        // Set httpOnly cookie alongside the response body token (backward-compatible)
        String token = tokens.get("token");
        writeAuthCookie(httpResponse, "jwt", token, "/api", 3600);                       // 1h
        writeAuthCookie(httpResponse, "refresh_token", tokens.get("refreshToken"),
                "/api/auth/refresh", 7L * 24 * 60 * 60);                                  // 7 jours

        return AuthResponse.builder()
                .token(token)
                .refreshToken(tokens.get("refreshToken"))
                .email(user.getEmail())
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .activeModules(resolveActiveModules(user))
                .garageType(resolveGarageType(user))
                .demoExpiresAt(resolveDemoExpiresAt(user))
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me(@AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.getCurrentUser(userDetails.getUsername());

        AuthResponse response = AuthResponse.builder()
                .email(user.getEmail())
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .activeModules(resolveActiveModules(user))
                .garageType(resolveGarageType(user))
                .demoExpiresAt(resolveDemoExpiresAt(user))
                .build();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/client-profile")
    public ResponseEntity<Map<String, Object>> getClientProfile(@AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.getCurrentUser(userDetails.getUsername());
        UUID clientId = resolveClientId(user);

        if (clientId == null) {
            return ResponseEntity.ok(Map.of(
                    "hasProfile", false,
                    "email", user.getEmail(),
                    "firstName", user.getFirstName(),
                    "lastName", user.getLastName(),
                    "phone", user.getPhone() != null ? user.getPhone() : ""
            ));
        }

        Client client = clientRepository.findById(clientId).orElseThrow();

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("hasProfile", true);
        profile.put("clientId", client.getId());
        profile.put("firstName", client.getFirstName());
        profile.put("lastName", client.getLastName());
        profile.put("email", client.getEmail());
        profile.put("phone", client.getPhone());
        profile.put("addressLine1", client.getAddressLine1());
        profile.put("zipCode", client.getZipCode());
        profile.put("city", client.getCity());
        profile.put("consentGiven", client.isConsentGiven());

        // Add vehicles
        List<Map<String, Object>> vehicles = client.getVehicles().stream()
                .map(v -> {
                    Map<String, Object> vehicleMap = new LinkedHashMap<>();
                    vehicleMap.put("id", v.getId());
                    vehicleMap.put("registrationNumber", v.getRegistrationNumber());
                    vehicleMap.put("brand", v.getBrand());
                    vehicleMap.put("model", v.getModel());
                    vehicleMap.put("year", v.getYear());
                    vehicleMap.put("fuelType", v.getFuelType());
                    vehicleMap.put("display", v.getDisplayLabel());
                    return vehicleMap;
                })
                .collect(java.util.stream.Collectors.toList());

        profile.put("vehicles", vehicles);

        return ResponseEntity.ok(profile);
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                           @AuthenticationPrincipal UserDetails userDetails) {
        authService.changePassword(
                userDetails.getUsername(),
                request.getCurrentPassword(),
                request.getNewPassword()
        );
        return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
    }

    @PutMapping("/profile")
    public ResponseEntity<AuthResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request,
                                                       @AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.updateProfile(
                userDetails.getUsername(),
                request.getFirstName(),
                request.getLastName(),
                request.getEmail(),
                request.getPhone()
        );

        AuthResponse response = AuthResponse.builder()
                .email(user.getEmail())
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .build();

        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        try {
            authService.requestPasswordReset(request.getEmail());
            return ResponseEntity.ok(Map.of(
                    "message", "Si un compte existe avec cet email, un lien de réinitialisation a été envoyé"
            ));
        } catch (Exception e) {
            // Return success even if user doesn't exist (security best practice)
            return ResponseEntity.ok(Map.of(
                    "message", "Si un compte existe avec cet email, un lien de réinitialisation a été envoyé"
            ));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(Map.of("message", "Mot de passe réinitialisé avec succès"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse httpResponse) {
        // Blacklist token from Authorization header
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtTokenProvider.validateToken(token)) {
                tokenBlacklistService.blacklistToken(token);
            }
        }
        // Blacklist token from httpOnly cookie if present
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("jwt".equals(cookie.getName()) && cookie.getValue() != null) {
                    if (jwtTokenProvider.validateToken(cookie.getValue())) {
                        tokenBlacklistService.blacklistToken(cookie.getValue());
                    }
                }
            }
        }
        com.monpetitatelier.util.AuthCookies.clearSession(httpResponse);

        return ResponseEntity.noContent().build();
    }

    /**
     * Referme une session « voir en tant que » et rend la main à l'administrateur.
     *
     * <p>Ce chemin est sous {@code /auth/**}, qui échappe au filtre JWT : le jeton est donc lu à la
     * main, comme pour {@code /logout}. Le jeton d'usurpation est révoqué au passage, pour qu'un
     * exemplaire copié ailleurs ne survive pas à la fin de la session.
     */
    @PostMapping("/stop-impersonation")
    public ResponseEntity<AuthResponse> stopImpersonation(HttpServletRequest request,
                                                          HttpServletResponse httpResponse) {
        String token = extractToken(request);
        if (token == null || !jwtTokenProvider.isAccessToken(token)
                || tokenBlacklistService.isBlacklisted(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String actorEmail = jwtTokenProvider.getActorFromToken(token);
        if (actorEmail == null) {
            // Jeton de session normale : il n'y a rien à refermer.
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        String targetEmail = jwtTokenProvider.getUsernameFromToken(token);

        AuthResponse response = impersonationService.stopImpersonation(actorEmail, targetEmail);
        tokenBlacklistService.blacklistToken(token);

        writeAuthCookie(httpResponse, "jwt", response.getToken(), "/api", 3600);
        writeAuthCookie(httpResponse, "refresh_token", response.getRefreshToken(),
                "/api/auth/refresh", 7L * 24 * 60 * 60);

        return ResponseEntity.ok(response);
    }

    /** Jeton porté par l'en-tête Authorization, à défaut par le cookie httpOnly. */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("jwt".equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    @PostMapping("/set-password")
    public ResponseEntity<?> setPassword(@Valid @RequestBody SetPasswordRequest request) {
        authService.setPasswordFirstConnection(request.getToken(), request.getPassword());
        return ResponseEntity.ok(Map.of("message", "Mot de passe défini avec succès"));
    }

    @GetMapping({"/validate-token/{token}", "/validate-token"})
    public ResponseEntity<TokenValidationResponse> validateToken(
            @PathVariable(required = false) String token,
            @RequestParam(name = "token", required = false) String tokenParam) {
        String effectiveToken = token != null ? token : tokenParam;
        try {
            VerificationToken verificationToken = authService.validateTokenAndGetUser(effectiveToken);
            User user = verificationToken.getUser();

            return ResponseEntity.ok(TokenValidationResponse.builder()
                    .valid(true)
                    .message("Token valide")
                    .userEmail(user.getEmail())
                    .userFirstName(user.getFirstName())
                    .build());
        } catch (Exception e) {
            return ResponseEntity.ok(TokenValidationResponse.builder()
                    .valid(false)
                    .message(e.getMessage())
                    .build());
        }
    }

    /**
     * Writes a hardened auth cookie: HttpOnly + Secure + SameSite=Strict.
     * SameSite closes the CSRF vector (CSRF protection is otherwise disabled for this stateless API).
     */
    private void writeAuthCookie(HttpServletResponse response, String name, String value, String path, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAgeSeconds)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(HttpServletRequest request, HttpServletResponse httpResponse) {
        String refreshToken = null;
        String authHeader = request.getHeader("X-Refresh-Token");
        if (authHeader != null && !authHeader.isBlank()) {
            refreshToken = authHeader;
        }
        if (refreshToken == null && request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("refresh_token".equals(cookie.getName())) {
                    refreshToken = cookie.getValue();
                    break;
                }
            }
        }
        // Only a genuine refresh token is accepted here (an access token must not be exchangeable).
        // Legacy tokens issued before the "type" claim (no type) are still tolerated for migration.
        String refreshType = refreshToken == null ? null : jwtTokenProvider.getTypeFromToken(refreshToken);
        if (refreshToken == null || !jwtTokenProvider.validateToken(refreshToken)
                || "access".equals(refreshType) || JwtTokenProvider.MFA_TYPE.equals(refreshType)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid or missing refresh token"));
        }
        if (tokenBlacklistService.isBlacklisted(refreshToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Refresh token has been revoked"));
        }
        // Blacklist old refresh token (rotation)
        tokenBlacklistService.blacklistToken(refreshToken);

        String email = jwtTokenProvider.getUsernameFromToken(refreshToken);
        UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        // Un compte désactivé, ou un refresh token émis avant le dernier changement de mot de
        // passe, ne doit pas pouvoir prolonger sa session de sept jours.
        if (!userDetails.isEnabled()
                || (userDetails instanceof UserPrincipal principal
                    && !principal.acceptsTokenIssuedAt(jwtTokenProvider.getIssuedAtFromToken(refreshToken)))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Session expirée"));
        }

        String newToken = jwtTokenProvider.generateToken(userDetails);
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(userDetails);

        writeAuthCookie(httpResponse, "jwt", newToken, "/api", 3600);
        writeAuthCookie(httpResponse, "refresh_token", newRefreshToken, "/api/auth/refresh", 7L * 24 * 3600);

        return ResponseEntity.ok(Map.of("token", newToken, "refreshToken", newRefreshToken));
    }

    @PostMapping("/sse-token")
    public ResponseEntity<Map<String, Object>> createSseToken(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String token = sseTokenService.createToken(userDetails.getUsername());
        return ResponseEntity.ok(Map.of("sseToken", token, "expiresIn", 30));
    }

    private UUID resolveClientId(User user) {
        if (user.getRole() == UserRole.CLIENT) {
            return clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId()).stream().findFirst()
                    .map(client -> client.getId())
                    .orElse(null);
        }
        return null;
    }

    /** Avec le fuseau du serveur, pour que le navigateur affiche la bonne heure. */
    private java.time.OffsetDateTime resolveDemoExpiresAt(User user) {
        if (user.getGarage() == null) {
            return null;
        }
        return garageRepository.findById(user.getGarage().getId())
                .filter(com.monpetitatelier.entity.Garage::isDemo)
                .map(com.monpetitatelier.entity.Garage::getDemoExpiresAt)
                .map(expiresAt -> expiresAt.atZone(java.time.ZoneId.systemDefault()).toOffsetDateTime())
                .orElse(null);
    }

    private String resolveGarageType(User user) {
        if (user.getGarage() == null) {
            return null;
        }
        return garageRepository.findById(user.getGarage().getId())
                .map(g -> g.getGarageType() != null ? g.getGarageType().name() : null)
                .orElse(null);
    }

    private List<String> resolveActiveModules(User user) {
        if (user.getGarage() == null) {
            return List.of();
        }
        return garageModuleService.getEnabledModules(user.getGarage().getId()).stream()
                .map(GarageModule::name)
                .toList();
    }
}
