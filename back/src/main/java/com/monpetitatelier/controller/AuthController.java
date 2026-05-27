package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.*;
import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.dto.response.TokenValidationResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.entity.enums.GarageModule;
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
import org.springframework.http.HttpStatus;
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

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserRole role = UserRole.valueOf(request.getRole().toUpperCase());

        User user = authService.register(
                request.getEmail(),
                request.getPassword(),
                request.getFirstName(),
                request.getLastName(),
                request.getPhone(),
                role
        );

        Map<String, String> tokens = authService.login(request.getEmail(), request.getPassword());

        AuthResponse response = AuthResponse.builder()
                .token(tokens.get("token"))
                .refreshToken(tokens.get("refreshToken"))
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .activeModules(resolveActiveModules(user))
                .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletResponse httpResponse) {
        try {
            Map<String, String> tokens = authService.login(request.getEmail(), request.getPassword());
            User user = authService.getCurrentUser(request.getEmail());

            auditLogService.log(user.getId(), user.getEmail(),
                    "AUTH:LOGIN_SUCCESS", "User", user.getId().toString(),
                    "Role: " + user.getRole().name());

            // Set httpOnly cookie alongside the response body token (backward-compatible)
            String token = tokens.get("token");
            Cookie jwtCookie = new Cookie("jwt", token);
            jwtCookie.setHttpOnly(true);
            jwtCookie.setSecure(true); // HTTPS only in production
            jwtCookie.setPath("/api");
            jwtCookie.setMaxAge(3600); // 1h
            httpResponse.addCookie(jwtCookie);

            String refreshToken = tokens.get("refreshToken");
            Cookie refreshCookie = new Cookie("refresh_token", refreshToken);
            refreshCookie.setHttpOnly(true);
            refreshCookie.setSecure(true);
            refreshCookie.setPath("/api/auth/refresh");
            refreshCookie.setMaxAge(7 * 24 * 60 * 60); // 7 days
            httpResponse.addCookie(refreshCookie);

            AuthResponse response = AuthResponse.builder()
                    .token(token)
                    .refreshToken(tokens.get("refreshToken"))
                    .email(user.getEmail())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .role(user.getRole().name())
                    .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                    .clientId(resolveClientId(user))
                    .activeModules(resolveActiveModules(user))
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            auditLogService.logAnonymous("AUTH:LOGIN_FAILED", "User", null,
                    "email=" + request.getEmail() + " reason=" + ex.getMessage());
            throw ex;
        }
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me(@AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.getCurrentUser(userDetails.getUsername());

        AuthResponse response = AuthResponse.builder()
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .activeModules(resolveActiveModules(user))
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
                    vehicleMap.put("display", v.getBrand() + " " + v.getModel() + " (" + v.getRegistrationNumber() + ")");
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
        // Clear the httpOnly cookie
        Cookie clearCookie = new Cookie("jwt", "");
        clearCookie.setHttpOnly(true);
        clearCookie.setSecure(true);
        clearCookie.setPath("/api");
        clearCookie.setMaxAge(0);
        httpResponse.addCookie(clearCookie);

        return ResponseEntity.noContent().build();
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
        if (refreshToken == null || !jwtTokenProvider.validateToken(refreshToken)) {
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

        String newToken = jwtTokenProvider.generateToken(userDetails);
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(userDetails);

        Cookie jwtCookie = new Cookie("jwt", newToken);
        jwtCookie.setHttpOnly(true);
        jwtCookie.setSecure(true);
        jwtCookie.setPath("/api");
        jwtCookie.setMaxAge(3600);
        httpResponse.addCookie(jwtCookie);

        Cookie refreshCookie = new Cookie("refresh_token", newRefreshToken);
        refreshCookie.setHttpOnly(true);
        refreshCookie.setSecure(true);
        refreshCookie.setPath("/api/auth/refresh");
        refreshCookie.setMaxAge(7 * 24 * 3600);
        httpResponse.addCookie(refreshCookie);

        return ResponseEntity.ok(Map.of("token", newToken, "refreshToken", newRefreshToken));
    }

    @PostMapping("/sse-token")
    public ResponseEntity<Map<String, Object>> createSseToken(@AuthenticationPrincipal UserDetails userDetails) {
        String token = sseTokenService.createToken(userDetails.getUsername());
        return ResponseEntity.ok(Map.of("sseToken", token, "expiresIn", 30));
    }

    private UUID resolveClientId(User user) {
        if (user.getRole() == UserRole.CLIENT) {
            return clientRepository.findByUserId(user.getId())
                    .map(client -> client.getId())
                    .orElse(null);
        }
        return null;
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
