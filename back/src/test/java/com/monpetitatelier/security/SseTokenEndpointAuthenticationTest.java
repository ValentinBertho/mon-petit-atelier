package com.monpetitatelier.security;

import com.monpetitatelier.service.SseTokenService;
import com.monpetitatelier.service.TokenBlacklistService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Authentification de la route qui délivre les jetons SSE.
 *
 * <p>Régression : le front ouvrait {@code /notifications/stream?token=<JWT>} alors que
 * {@link JwtAuthenticationFilter} ne lit que {@code ?sseToken=<jeton éphémère>} depuis SEC-02 —
 * 401 en boucle, aucune notification temps réel. Le correctif front passe par
 * {@code POST /auth/sse-token}, mais cette route tombait sous le motif public {@code /auth/**} :
 * le filtre JWT ne s'exécutait pas, le {@code SecurityContext} restait vide et le contrôleur
 * recevait un principal {@code null}. Il faut donc que le filtre traite cette route-là.
 */
@ExtendWith(MockitoExtension.class)
class SseTokenEndpointAuthenticationTest {

    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private UserDetailsService userDetailsService;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private SseTokenService sseTokenService;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService,
                tokenBlacklistService, sseTokenService);
    }

    @Test
    @DisplayName("La demande de jeton SSE est authentifiée, malgré le motif public /auth/**")
    void sseTokenEndpointIsFiltered() {
        assertThat(filter.shouldNotFilter(request("/auth/sse-token"))).isFalse();
    }

    /**
     * Même défaut que ci-dessus, resté invisible plus longtemps : ces routes déclarent un
     * {@code @AuthenticationPrincipal UserDetails} et le déréférencent sans le vérifier. Filtre
     * sauté, le principal est nul et l'appel part en NPE — HTTP 500 au lieu de 401, ou au lieu
     * du profil demandé quand l'appelant présentait pourtant un jeton valide.
     */
    @ParameterizedTest
    @ValueSource(strings = {"/auth/me", "/auth/client-profile", "/auth/change-password", "/auth/profile"})
    @DisplayName("Les routes /auth/** qui s'exécutent au nom de l'appelant passent par le filtre")
    void principalBearingAuthRoutesAreFiltered(String path) {
        assertThat(filter.shouldNotFilter(request(path))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/auth/login", "/auth/register", "/auth/refresh", "/auth/forgot-password"})
    @DisplayName("Les autres routes d'authentification restent publiques")
    void otherAuthRoutesStayPublic(String path) {
        assertThat(filter.shouldNotFilter(request(path))).isTrue();
    }

    private HttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        return request;
    }
}
