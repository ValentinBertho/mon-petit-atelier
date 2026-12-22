package com.monpetitatelier.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

/**
 * Limitation de débit, et son interrupteur.
 *
 * <p>Les quotas sont comptés par IP. Sous k6, les VU partagent l'adresse du runner : le
 * benchmark nocturne encaissait 2 063 réponses 429 sur 2 324 requêtes et dépassait son seuil
 * de taux d'erreur sans qu'aucune régression n'existe. D'où {@code app.rate-limit.enabled},
 * réservé au test de charge — ces tests fixent les deux comportements, actif et inactif.
 */
class RateLimitingFilterTest {

    private RateLimitingFilter filtre;

    @BeforeEach
    void setUp() {
        filtre = new RateLimitingFilter();
        activer(true);
    }

    private void activer(boolean actif) {
        ReflectionTestUtils.setField(filtre, "enabled", actif);
    }

    @Test
    @DisplayName("Actif : la 6e connexion depuis la même IP est refusée en 429")
    void sixiemeConnexionRefusee() throws Exception {
        FilterChain chaine = mock(FilterChain.class);

        for (int i = 0; i < 5; i++) {
            assertThat(appeler("/api/auth/login", chaine)).isEqualTo(200);
        }

        assertThat(appeler("/api/auth/login", chaine)).isEqualTo(429);
        // La requête refusée n'atteint pas la suite de la chaîne.
        verify(chaine, times(5)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Actif : une inspection complète envoie ses photos sans être refusée")
    void photosDuneInspection() throws Exception {
        FilterChain chaine = mock(FilterChain.class);

        for (int i = 0; i < 30; i++) {
            assertThat(appeler("/api/upload", chaine)).isEqualTo(200);
        }

        assertThat(appeler("/api/upload", chaine)).isEqualTo(429);
    }

    @Test
    @DisplayName("Inactif : le quota de connexion ne s'applique plus")
    void quotaLeveQuandDesactive() throws Exception {
        activer(false);
        FilterChain chaine = mock(FilterChain.class);

        for (int i = 0; i < 50; i++) {
            assertThat(appeler("/api/auth/login", chaine)).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Inactif : les routes publiques non plus")
    void quotaPublicLeveQuandDesactive() throws Exception {
        activer(false);
        FilterChain chaine = mock(FilterChain.class);

        for (int i = 0; i < 100; i++) {
            assertThat(appeler("/api/public/garages/garage-martin-fils", chaine)).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Actif : les routes sans quota passent sans être comptées")
    void routeSansQuota() throws Exception {
        FilterChain chaine = mock(FilterChain.class);

        for (int i = 0; i < 100; i++) {
            assertThat(appeler("/api/garages/1/quotes", chaine)).isEqualTo(200);
        }
    }

    private int appeler(String uri, FilterChain chaine) throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest("POST", uri);
        requete.setRequestURI(uri);
        requete.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        filtre.doFilter(requete, reponse, chaine);
        return reponse.getStatus();
    }
}
