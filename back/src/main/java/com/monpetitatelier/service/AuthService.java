package com.monpetitatelier.service;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.TokenType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private String normalizeToken(String tokenString) {
        return tokenString == null ? null : tokenString.trim();
    }


    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final VerificationTokenService verificationTokenService;
    private final EmailService emailService;

    @Transactional
    public User register(String email, String password, String firstName, String lastName, String phone, UserRole role) {
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already in use: " + email);
        }

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .role(role)
                .enabled(true)
                .build();

        User saved = userRepository.save(user);
        log.info("[AUTH] Inscription → {} rôle={}", email, role);
        return saved;
    }

    public Map<String, String> login(String email, String password) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

        String token = jwtTokenProvider.generateToken(userPrincipal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(userPrincipal);

        Map<String, String> tokens = new HashMap<>();
        tokens.put("token", token);
        tokens.put("refreshToken", refreshToken);

        log.info("[AUTH] Connexion → {}", email);
        return tokens;
    }

    public User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        User user = getCurrentUser(email);

        // Verify current password
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        // Update password
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Transactional
    public User updateProfile(String email, String firstName, String lastName, String newEmail, String phone) {
        User user = getCurrentUser(email);

        // Check if new email is different and not already in use
        if (newEmail != null && !newEmail.equals(email)) {
            if (userRepository.existsByEmail(newEmail)) {
                throw new ConflictException("Email already in use: " + newEmail);
            }
            user.setEmail(newEmail);
        }

        if (firstName != null) {
            user.setFirstName(firstName);
        }
        if (lastName != null) {
            user.setLastName(lastName);
        }
        if (phone != null) {
            user.setPhone(phone);
        }

        return userRepository.save(user);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendFirstConnectionEmail(String email) {
        User user = getCurrentUser(email);
        sendFirstConnectionEmail(user);
    }

    @Transactional
    public void sendFirstConnectionEmail(User user) {

        log.info("Send first-connection email for user {}", user.getEmail());

        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }

        // Create verification token (valid for 24 hours)
        VerificationToken token = verificationTokenService.createToken(user, TokenType.FIRST_CONNECTION, 24);

        // Send email
        emailService.sendFirstConnectionEmail(user.getEmail(), user.getFirstName(), token.getToken());
    }

    @Transactional
    public void requestPasswordReset(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        // Create verification token (valid for 1 hour)
        VerificationToken token = verificationTokenService.createToken(user, TokenType.PASSWORD_RESET, 1);

        // Send email
        emailService.sendPasswordResetEmail(user.getEmail(), user.getFirstName(), token.getToken());
    }

    @Transactional
    public void resetPassword(String tokenString, String newPassword) {
        // Validate token
        VerificationToken token = verificationTokenService.validateToken(normalizeToken(tokenString));

        if (token.getType() != TokenType.PASSWORD_RESET) {
            throw new IllegalStateException("Invalid token type for password reset");
        }

        // Update password
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        log.info("[AUTH] Mot de passe réinitialisé → {}", user.getEmail());

        // Mark token as used
        verificationTokenService.markTokenAsUsed(token);
    }

    @Transactional
    public void setPasswordFirstConnection(String tokenString, String newPassword) {
        // Validate token
        VerificationToken token = verificationTokenService.validateToken(normalizeToken(tokenString));

        if (token.getType() != TokenType.FIRST_CONNECTION) {
            throw new IllegalStateException("Invalid token type for first connection");
        }

        // Set password
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setEnabled(true);
        userRepository.save(user);

        // Mark token as used
        verificationTokenService.markTokenAsUsed(token);
    }

    @Transactional(readOnly = true)
    public VerificationToken validateTokenAndGetUser(String tokenString) {
        return verificationTokenService.validateToken(normalizeToken(tokenString));
    }
}
