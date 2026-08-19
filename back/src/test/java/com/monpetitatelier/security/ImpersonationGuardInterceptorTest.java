package com.monpetitatelier.security;

import com.monpetitatelier.service.AuditLogService;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Garde-fou des sessions d'observation.
 *
 * <p>C'est la pièce qui rend l'usurpation acceptable : sans elle, un admin en diagnostic peut
 * déclencher un e-mail chez un vrai client du garage ou effacer des données, sans possibilité de
 * revenir en arrière.
 */
@ExtendWith(MockitoExtension.class)
class ImpersonationGuardInterceptorTest {

    @Mock private AuditLogService auditLogService;
    @InjectMocks private ImpersonationGuardInterceptor interceptor;

    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        response = new MockHttpServletResponse();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("pierre@garage.fr", null, java.util.List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest request(String method, String path, boolean impersonated) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        req.setServletPath(path);
        if (impersonated) {
            req.setAttribute(JwtAuthenticationFilter.IMPERSONATOR_ATTRIBUTE, "admin@mpa.fr");
        }
        return req;
    }

    @Test
    @DisplayName("Session normale : le garde-fou ne s'applique pas")
    void normalSessionIsUntouched() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("POST", "/garages/1/invoices/2/send-email", false), response, new Object());

        assertThat(proceed).isTrue();
        verifyNoInteractions(auditLogService);
    }

    @Test
    @DisplayName("Usurpation : un envoi d'e-mail au client est bloqué en 403")
    void outboundEmailIsBlockedWhileImpersonating() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("POST", "/garages/1/invoices/2/send-email", true), response, new Object());

        assertThat(proceed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
        assertThat(response.getContentAsString()).contains("voir en tant que");
        verify(auditLogService).log(isNull(), eq("admin@mpa.fr"),
                eq("ADMIN:IMPERSONATE_BLOCKED"), anyString(), isNull(), anyString());
    }

    @Test
    @DisplayName("Usurpation : la console d'administration est fermée (pas de ré-escalade)")
    void adminSurfaceIsBlockedWhileImpersonating() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("POST", "/admin/impersonate/42", true), response, new Object());

        assertThat(proceed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    @DisplayName("Usurpation : l'effacement RGPD est bloqué")
    void gdprDeletionIsBlockedWhileImpersonating() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("DELETE", "/gdpr/account", true), response, new Object());

        assertThat(proceed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    @DisplayName("Usurpation : la lecture passe et n'encombre pas le journal")
    void readsArePermittedAndNotAudited() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("GET", "/garages/1/invoices", true), response, new Object());

        assertThat(proceed).isTrue();
        verifyNoInteractions(auditLogService);
    }

    @Test
    @DisplayName("Usurpation : une écriture autorisée passe, mais laisse une trace au nom de l'admin")
    void permittedWritesAreAuditedUnderTheRealActor() throws Exception {
        boolean proceed = interceptor.preHandle(
                request("PATCH", "/garages/1/appointments/2", true), response, new Object());

        assertThat(proceed).isTrue();
        verify(auditLogService).log(isNull(), eq("admin@mpa.fr"),
                eq("ADMIN:IMPERSONATE_WRITE"), anyString(), isNull(),
                contains("PATCH /garages/1/appointments/2"));
    }
}
