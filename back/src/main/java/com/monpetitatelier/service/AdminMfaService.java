package com.monpetitatelier.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.monpetitatelier.dto.response.MfaSetupResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.util.Totp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.util.Base64;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Double authentification par application (TOTP) des administrateurs plateforme.
 *
 * <p>Réservée au rôle ADMIN : il voit les données de tous les ateliers, peut supprimer un garage
 * et remettre la base à zéro. Les gérants et mécaniciens ne sont pas concernés.
 *
 * <p>Déroulé : un mot de passe correct ne donne qu'un jeton intermédiaire de cinq minutes
 * ({@link #issueChallenge}). À la première connexion, l'admin associe son application
 * ({@link #startEnrollment}) ; ensuite, et dès ce premier code, {@link #verify} ouvre la session.
 * Les codes faux comptent dans le même verrou que les mots de passe faux, et un mot de passe
 * correct ne remet pas ce compteur à zéro tant que le code n'a pas été validé.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminMfaService {

    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final LoginAttemptService loginAttemptService;

    private Clock clock = Clock.systemUTC();

    @Value("${app.security.admin-mfa.enabled:true}")
    private boolean enabled = true;

    @Value("${app.security.admin-mfa.issuer:Mon Petit Atelier}")
    private String issuer = "Mon Petit Atelier";

    void setClock(Clock clock) {
        this.clock = clock;
    }

    public boolean isRequiredFor(User user) {
        return enabled && user.getRole() == UserRole.ADMIN;
    }

    public String issueChallenge(User user) {
        return jwtTokenProvider.generateMfaToken(UserPrincipal.create(user));
    }

    @Transactional
    public MfaSetupResponse startEnrollment(String mfaToken) {
        User user = userFromChallenge(mfaToken);
        if (user.isTotpEnabled()) {
            throw new ConflictException("La double authentification est déjà configurée pour ce compte");
        }
        String secret = Totp.newSecret();
        user.setTotpSecret(secret);
        user.setTotpLastStep(null);
        userRepository.save(user);

        String uri = Totp.otpauthUri(issuer, user.getEmail(), secret);
        return new MfaSetupResponse(uri, qrCodeDataUrl(uri), secret);
    }

    /** Compte authentifié, et vrai si ce code vient d'associer l'application. */
    public record Verification(User user, boolean enrolled) {
    }

    /** Vérifie le code ; à la première réussite, l'application est définitivement associée. */
    @Transactional
    public Verification verify(String mfaToken, String code) {
        User user = userFromChallenge(mfaToken);
        loginAttemptService.assertNotLocked(user.getEmail());
        if (user.getTotpSecret() == null) {
            throw new BadRequestException("Associez d'abord votre application d'authentification");
        }

        OptionalLong step = Totp.matchingStep(user.getTotpSecret(), code,
                clock.instant().getEpochSecond(), user.getTotpLastStep());
        if (step.isEmpty()) {
            loginAttemptService.recordFailure(user.getEmail());
            throw new BadCredentialsException("Code de vérification invalide");
        }

        boolean firstEnrollment = !user.isTotpEnabled();
        user.setTotpLastStep(step.getAsLong());
        user.setTotpEnabled(true);
        userRepository.save(user);
        loginAttemptService.recordSuccess(user.getEmail());
        tokenBlacklistService.blacklistToken(mfaToken);
        if (firstEnrollment) {
            log.info("[AUTH] Double authentification activée → {}", LogMask.email(user.getEmail()));
        }
        return new Verification(user, firstEnrollment);
    }

    private User userFromChallenge(String mfaToken) {
        if (mfaToken == null || !jwtTokenProvider.isMfaToken(mfaToken)
                || tokenBlacklistService.isBlacklisted(mfaToken)) {
            throw new BadCredentialsException("Étape de connexion expirée");
        }
        String email = jwtTokenProvider.getUsernameFromToken(mfaToken);
        User user = userRepository.findByEmail(email)
                .filter(User::isEnabled)
                .orElseThrow(() -> new BadCredentialsException("Compte indisponible"));
        if (!isRequiredFor(user)
                || !UserPrincipal.create(user).acceptsTokenIssuedAt(jwtTokenProvider.getIssuedAtFromToken(mfaToken))) {
            throw new BadCredentialsException("Étape de connexion expirée");
        }
        return user;
    }

    private String qrCodeDataUrl(String content) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 240, 240,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", png);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
        } catch (Exception e) {
            log.warn("[AUTH] QR code de double authentification non généré : {}", e.getMessage());
            return null;
        }
    }
}
