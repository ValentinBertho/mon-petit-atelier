package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.MfaSetupResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.util.Totp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Double authentification : réservée aux admins, codes faux comptés, codes rejoués refusés. */
@ExtendWith(MockitoExtension.class)
class AdminMfaServiceTest {

    private static final String TOKEN = "jeton-mfa";
    private static final long NOW = 1_700_000_000L;

    @Mock private UserRepository userRepository;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private LoginAttemptService loginAttemptService;
    @InjectMocks private AdminMfaService service;

    private User admin;

    @BeforeEach
    void setUp() {
        service.setClock(Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));
        admin = user("admin@monpetitatelier.fr", UserRole.ADMIN);
        lenient().when(jwtTokenProvider.isMfaToken(TOKEN)).thenReturn(true);
        lenient().when(jwtTokenProvider.getUsernameFromToken(TOKEN)).thenReturn(admin.getEmail());
        lenient().when(jwtTokenProvider.getIssuedAtFromToken(TOKEN)).thenReturn(Instant.ofEpochSecond(NOW));
        lenient().when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
    }

    private static User user(String email, UserRole role) {
        User user = User.builder().email(email).password("x").firstName("A").lastName("B")
                .role(role).enabled(true).build();
        user.setId(UUID.randomUUID());
        return user;
    }

    private String currentCode() {
        return Totp.codeAt(admin.getTotpSecret(), Totp.stepAt(NOW));
    }

    @Test
    void onlyAdminsAreAskedForASecondFactor() {
        assertThat(service.isRequiredFor(admin)).isTrue();
        assertThat(service.isRequiredFor(user("pierre.martin@monpetitatelier.fr", UserRole.GARAGE_OWNER))).isFalse();
        assertThat(service.isRequiredFor(user("lucas.bernard@monpetitatelier.fr", UserRole.MECHANIC))).isFalse();
        assertThat(service.isRequiredFor(user("client@exemple.fr", UserRole.CLIENT))).isFalse();
    }

    @Test
    void enrolmentStoresASecretThatOnlyProtectsTheAccountOnceAFirstCodeIsValid() {
        MfaSetupResponse setup = service.startEnrollment(TOKEN);

        assertThat(setup.secret()).isEqualTo(admin.getTotpSecret());
        assertThat(setup.qrCodeDataUrl()).startsWith("data:image/png;base64,");
        assertThat(admin.isTotpEnabled()).isFalse();

        AdminMfaService.Verification result = service.verify(TOKEN, currentCode());

        assertThat(result.enrolled()).isTrue();
        assertThat(admin.isTotpEnabled()).isTrue();
        verify(loginAttemptService).recordSuccess(admin.getEmail());
        verify(tokenBlacklistService).blacklistToken(TOKEN);
    }

    @Test
    void anEnrolledAccountCannotBeReEnrolledWithTheChallengeAlone() {
        admin.setTotpSecret(Totp.newSecret());
        admin.setTotpEnabled(true);

        assertThatThrownBy(() -> service.startEnrollment(TOKEN)).isInstanceOf(ConflictException.class);
    }

    @Test
    void aWrongCodeCountsTowardsTheLockAndOpensNothing() {
        admin.setTotpSecret(Totp.newSecret());
        admin.setTotpEnabled(true);

        assertThatThrownBy(() -> service.verify(TOKEN, "000000".equals(currentCode()) ? "111111" : "000000"))
                .isInstanceOf(BadCredentialsException.class);
        verify(loginAttemptService).assertNotLocked(admin.getEmail());
        verify(loginAttemptService).recordFailure(admin.getEmail());
        verify(loginAttemptService, never()).recordSuccess(any());
        verify(tokenBlacklistService, never()).blacklistToken(any());
    }

    @Test
    void aCodeAlreadyUsedCannotBeReplayed() {
        admin.setTotpSecret(Totp.newSecret());
        admin.setTotpEnabled(true);
        String code = currentCode();

        service.verify(TOKEN, code);
        assertThat(admin.getTotpLastStep()).isEqualTo(Totp.stepAt(NOW));

        assertThatThrownBy(() -> service.verify(TOKEN, code)).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void aSessionTokenOrAUsedChallengeIsNotAcceptedAsAChallenge() {
        when(jwtTokenProvider.isMfaToken("jeton-de-session")).thenReturn(false);
        assertThatThrownBy(() -> service.verify("jeton-de-session", "123456"))
                .isInstanceOf(BadCredentialsException.class);

        when(tokenBlacklistService.isBlacklisted(TOKEN)).thenReturn(true);
        assertThatThrownBy(() -> service.verify(TOKEN, "123456")).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void aChallengeForANonAdminAccountIsRefused() {
        User owner = user("pierre.martin@monpetitatelier.fr", UserRole.GARAGE_OWNER);
        when(jwtTokenProvider.getUsernameFromToken(TOKEN)).thenReturn(owner.getEmail());
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> service.startEnrollment(TOKEN)).isInstanceOf(BadCredentialsException.class);
    }
}
