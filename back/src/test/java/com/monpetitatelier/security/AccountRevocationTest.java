package com.monpetitatelier.security;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.GlobalExceptionHandler;
import com.monpetitatelier.service.SseTokenService;
import com.monpetitatelier.service.TokenBlacklistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.context.request.ServletWebRequest;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Un compte désactivé, ou une session ouverte avant un changement de mot de passe, n'a plus accès.
 *
 * <p>Avant l'audit du 10/11/2026, {@code UserPrincipal.isEnabled()} renvoyait {@code true} en dur :
 * désactiver un mécanicien parti de l'atelier, ou un compte depuis l'admin, n'avait aucun effet —
 * la connexion répondait 200.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountRevocationTest {

    private static final String JWT = "jeton";
    private static final String EMAIL = "lucas@martin.fr";

    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private UserDetailsService userDetailsService;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private SseTokenService sseTokenService;

    private JwtAuthenticationFilter filter;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService, tokenBlacklistService, sseTokenService);
        when(jwtTokenProvider.isAccessToken(JWT)).thenReturn(true);
        when(jwtTokenProvider.getUsernameFromToken(JWT)).thenReturn(EMAIL);
        when(tokenBlacklistService.isBlacklisted(anyString())).thenReturn(false);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Le principal reflète l'état du compte")
    void principalReflectsEnabledFlag() {
        assertThat(UserPrincipal.create(user(true, null)).isEnabled()).isTrue();
        assertThat(UserPrincipal.create(user(false, null)).isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Un compte désactivé ne se connecte plus par mot de passe")
    void disabledAccountCannotLogIn() {
        User disabled = user(false, null);
        disabled.setPassword(encoder.encode("Test1234!"));
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(UserPrincipal.create(disabled));
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(encoder);

        assertThatThrownBy(() -> provider.authenticate(new UsernamePasswordAuthenticationToken(EMAIL, "Test1234!")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    @DisplayName("L'échec de connexion répond 401, sans dire si le compte existe ou est désactivé")
    void authenticationFailureIsA401() {
        var response = new GlobalExceptionHandler().handleAuthenticationException(
                new DisabledException("User is disabled"), new ServletWebRequest(new MockHttpServletRequest()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).containsEntry("message", "Email ou mot de passe incorrect");
    }

    @Test
    @DisplayName("Un jeton encore valide n'ouvre plus la session d'un compte désactivé")
    void disabledAccountTokenIsIgnored() throws Exception {
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(UserPrincipal.create(user(false, null)));

        runFilter();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("Un jeton émis avant le changement de mot de passe est refusé")
    void tokenIssuedBeforePasswordChangeIsIgnored() throws Exception {
        LocalDateTime changedAt = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(UserPrincipal.create(user(true, changedAt)));
        when(jwtTokenProvider.getIssuedAtFromToken(JWT)).thenReturn(instant(changedAt.minusMinutes(5)));

        runFilter();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("Un jeton émis après le changement de mot de passe reste valable, même dans la seconde")
    void tokenIssuedAfterPasswordChangeIsAccepted() throws Exception {
        LocalDateTime changedAt = LocalDateTime.of(2026, 11, 10, 14, 0, 0, 700_000_000);
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(UserPrincipal.create(user(true, changedAt)));
        // Le claim iat est tronqué à la seconde : 14:00:00, avant les 700 ms du changement.
        when(jwtTokenProvider.getIssuedAtFromToken(JWT)).thenReturn(instant(changedAt.withNano(0)));

        runFilter();

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo(EMAIL);
    }

    @Test
    @DisplayName("Changer le mot de passe d'un compte date le changement ; le créer ne révoque rien")
    void passwordChangeIsTimestamped() {
        User created = User.builder().email(EMAIL).password("ancien").role(UserRole.MECHANIC)
                .firstName("Lucas").lastName("Bernard").enabled(true).build();
        assertThat(created.getCredentialsChangedAt()).isNull();

        created.setPassword("ancien");
        assertThat(created.getCredentialsChangedAt()).isNull();

        created.setPassword("nouveau");
        assertThat(created.getCredentialsChangedAt()).isNotNull();
    }

    private void runFilter() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/garages/x/invoices");
        request.setServletPath("/garages/x/invoices");
        request.addHeader("Authorization", "Bearer " + JWT);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    private static User user(boolean enabled, LocalDateTime credentialsChangedAt) {
        User user = User.builder()
                .email(EMAIL)
                .password("x")
                .firstName("Lucas")
                .lastName("Bernard")
                .role(UserRole.MECHANIC)
                .enabled(enabled)
                .credentialsChangedAt(credentialsChangedAt)
                .build();
        user.setId(UUID.randomUUID());
        return user;
    }

    private static Instant instant(LocalDateTime dateTime) {
        return dateTime.atZone(ZoneId.systemDefault()).toInstant();
    }
}
