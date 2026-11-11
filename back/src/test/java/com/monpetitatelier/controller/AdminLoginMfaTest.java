package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.LoginRequest;
import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le mot de passe seul n'ouvre pas de session ADMIN, et ne change rien pour les autres comptes :
 * un gérant se connecte toujours en une étape.
 */
@ExtendWith(MockitoExtension.class)
class AdminLoginMfaTest {

    @Mock private AuthService authService;
    @Mock private ClientRepository clientRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private SseTokenService sseTokenService;
    @Mock private UserDetailsService userDetailsService;
    @Mock private GarageModuleService garageModuleService;
    @Mock private ImpersonationService impersonationService;
    @Mock private AdminMfaService adminMfaService;

    @InjectMocks private AuthController authController;

    private User stubLogin(String email, UserRole role) {
        User user = User.builder().email(email).password("x").firstName("A").lastName("B")
                .role(role).enabled(true).build();
        user.setId(UUID.randomUUID());
        when(authService.authenticate(email, "secret")).thenReturn(UserPrincipal.create(user));
        when(authService.getCurrentUser(email)).thenReturn(user);
        when(adminMfaService.isRequiredFor(user)).thenReturn(role == UserRole.ADMIN);
        return user;
    }

    private static LoginRequest request(String email) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword("secret");
        return request;
    }

    @Test
    void anAdminPasswordGivesAChallengeAndNoSession() {
        User admin = stubLogin("admin@monpetitatelier.fr", UserRole.ADMIN);
        when(adminMfaService.issueChallenge(admin)).thenReturn("jeton-mfa");
        MockHttpServletResponse http = new MockHttpServletResponse();

        AuthResponse body = authController.login(request(admin.getEmail()), http).getBody();

        assertThat(body.getMfaRequired()).isTrue();
        assertThat(body.getMfaSetupRequired()).isTrue();
        assertThat(body.getMfaToken()).isEqualTo("jeton-mfa");
        assertThat(body.getToken()).isNull();
        assertThat(body.getRefreshToken()).isNull();
        assertThat(http.getHeaders("Set-Cookie")).isEmpty();
        verify(authService, never()).issueTokens(any());
        verify(authService, never()).recordSuccessfulLogin(any());
    }

    @Test
    void aGarageOwnerStillLogsInWithThePasswordAlone() {
        User owner = stubLogin("pierre.martin@monpetitatelier.fr", UserRole.GARAGE_OWNER);
        when(authService.issueTokens(any())).thenReturn(Map.of("token", "acces", "refreshToken", "refresh"));
        MockHttpServletResponse http = new MockHttpServletResponse();

        AuthResponse body = authController.login(request(owner.getEmail()), http).getBody();

        assertThat(body.getToken()).isEqualTo("acces");
        assertThat(body.getMfaRequired()).isNull();
        assertThat(http.getHeaders("Set-Cookie")).hasSize(2);
        verify(authService).recordSuccessfulLogin(owner.getEmail());
        verify(adminMfaService, never()).issueChallenge(any());
    }

    @Test
    void aChallengeTokenIsNeitherASessionNorARefreshToken() {
        JwtTokenProvider provider = new JwtTokenProvider(new MockEnvironment());
        ReflectionTestUtils.setField(provider, "jwtSecret",
                "un-secret-de-test-suffisamment-long-pour-hs512-un-secret-de-test-suffisamment-long");
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 3_600_000L);
        ReflectionTestUtils.setField(provider, "jwtRefreshExpirationMs", 604_800_000L);
        provider.init();
        User admin = User.builder().email("admin@monpetitatelier.fr").password("x").firstName("A")
                .lastName("B").role(UserRole.ADMIN).enabled(true).build();
        admin.setId(UUID.randomUUID());

        String challenge = provider.generateMfaToken(UserPrincipal.create(admin));

        assertThat(provider.isMfaToken(challenge)).isTrue();
        assertThat(provider.isAccessToken(challenge)).isFalse();
        assertThat(provider.isRefreshToken(challenge)).isFalse();
        assertThat(provider.isMfaToken(provider.generateToken(UserPrincipal.create(admin)))).isFalse();
    }
}
