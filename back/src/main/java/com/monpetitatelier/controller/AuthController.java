package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.ChangePasswordRequest;
import com.monpetitatelier.dto.request.LoginRequest;
import com.monpetitatelier.dto.request.RegisterRequest;
import com.monpetitatelier.dto.request.UpdateProfileRequest;
import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final ClientRepository clientRepository;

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
                .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        Map<String, String> tokens = authService.login(request.getEmail(), request.getPassword());
        User user = authService.getCurrentUser(request.getEmail());

        AuthResponse response = AuthResponse.builder()
                .token(tokens.get("token"))
                .refreshToken(tokens.get("refreshToken"))
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole().name())
                .garageId(user.getGarage() != null ? user.getGarage().getId() : null)
                .clientId(resolveClientId(user))
                .build();

        return ResponseEntity.ok(response);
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
                .build();

        return ResponseEntity.ok(response);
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

    private UUID resolveClientId(User user) {
        if (user.getRole() == UserRole.CLIENT) {
            return clientRepository.findByUserId(user.getId())
                    .map(client -> client.getId())
                    .orElse(null);
        }
        return null;
    }
}
