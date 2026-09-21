package com.monpetitatelier.service;

import com.monpetitatelier.entity.AuditLog;
import com.monpetitatelier.repository.AuditLogRepository;
import com.monpetitatelier.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * Journal d'audit : ce qui est capturé, et quand.
 *
 * <p>Le cœur des cas ci-dessous est l'instant de la capture. L'écriture est asynchrone ; le
 * contexte de la requête et le principal authentifié ne la suivent pas sur le fil de tâche. Tant
 * que {@code @Async} portait sur la méthode publique, {@code ip_address} partait systématiquement
 * à {@code null} — et personne ne le voyait, puisque la colonne est facultative.
 */
@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock private AuditLogWriter auditLogWriter;
    @Mock private AuditLogRepository auditLogRepository;
    @InjectMocks private AuditLogService auditLogService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private AuditLog captured() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogWriter).persist(captor.capture());
        return captor.getValue();
    }

    private UUID authenticateAs(String email, String impersonatedBy) {
        UUID userId = UUID.randomUUID();
        UserPrincipal principal = new UserPrincipal(userId, email, "x",
                List.of(new SimpleGrantedAuthority("ROLE_GARAGE_OWNER")), impersonatedBy);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        return userId;
    }

    private void bindRequest(String forwardedFor, String remoteAddr) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    @DisplayName("L'acteur est résolu depuis le SecurityContext de l'appelant")
    void currentUserIsResolvedFromSecurityContext() {
        UUID userId = authenticateAs("pierre.martin@monpetitatelier.fr", null);

        auditLogService.logCurrentUser("INVOICE:ISSUED", "Invoice", "42", "Facture FA-202609-0001 émise");

        AuditLog entry = captured();
        assertThat(entry.getUserId()).isEqualTo(userId);
        assertThat(entry.getUserEmail()).isEqualTo("pierre.martin@monpetitatelier.fr");
        assertThat(entry.getAction()).isEqualTo("INVOICE:ISSUED");
        assertThat(entry.getEntityType()).isEqualTo("Invoice");
        assertThat(entry.getEntityId()).isEqualTo("42");
    }

    @Test
    @DisplayName("L'IP est lue à l'appel, pas à l'écriture — le contexte de requête ne suit pas le fil @Async")
    void ipIsCapturedOnTheCallingThread() {
        authenticateAs("pierre.martin@monpetitatelier.fr", null);
        bindRequest("203.0.113.7, 10.0.0.1", "10.0.0.1");

        auditLogService.logCurrentUser("QUOTE:SENT", "Quote", "7", "Devis envoyé");

        // Le contexte disparaît aussitôt après la requête : si la lecture avait été différée,
        // l'entrée serait partie sans IP.
        RequestContextHolder.resetRequestAttributes();
        assertThat(captured().getIpAddress()).isEqualTo("203.0.113.7");
    }

    @Test
    @DisplayName("Sans X-Forwarded-For, on retombe sur l'adresse de la socket")
    void ipFallsBackToRemoteAddress() {
        bindRequest(null, "198.51.100.4");

        auditLogService.logAnonymous("AUTH:LOGIN_FAILED", "User", null, "Identifiants invalides");

        assertThat(captured().getIpAddress()).isEqualTo("198.51.100.4");
    }

    @Test
    @DisplayName("Pendant une session « voir en tant que », le détail nomme l'admin réel")
    void impersonationNamesTheRealActor() {
        UUID targetId = authenticateAs("pierre.martin@monpetitatelier.fr", "admin@monpetitatelier.fr");

        auditLogService.logCurrentUser("CLIENT:UPDATED", "Client", "9", "Fiche client modifiée (téléphone)");

        AuditLog entry = captured();
        // L'action est bien portée par les droits de la cible : c'est elle qui figure comme acteur.
        assertThat(entry.getUserId()).isEqualTo(targetId);
        assertThat(entry.getDetail())
                .contains("Fiche client modifiée (téléphone)")
                .contains("via l'admin admin@monpetitatelier.fr");
    }

    @Test
    @DisplayName("Hors session authentifiée, l'entrée est anonyme plutôt qu'absente")
    void withoutPrincipalTheEntryIsAnonymous() {
        auditLogService.logCurrentUser("GDPR:CLIENT_ANONYMIZED", "Client", "3", "Purge de rétention");

        AuditLog entry = captured();
        assertThat(entry.getUserId()).isNull();
        assertThat(entry.getUserEmail()).isNull();
        assertThat(entry.getAction()).isEqualTo("GDPR:CLIENT_ANONYMIZED");
    }

    @Test
    @DisplayName("Un détail plus long que la colonne est tronqué, pas rejeté par la base")
    void detailIsTruncatedToColumnLength() {
        auditLogService.logAnonymous("QUOTE:CREATED", "Quote", "1", "x".repeat(5000));

        String detail = captured().getDetail();
        assertThat(detail).hasSize(2000).endsWith("…");
    }

    @Test
    @DisplayName("currentUserId() renvoie null hors session")
    void currentUserIdIsNullWithoutSession() {
        assertThat(auditLogService.currentUserId()).isNull();
        UUID userId = authenticateAs("mecano@monpetitatelier.fr", null);
        assertThat(auditLogService.currentUserId()).isEqualTo(userId);
    }

    /**
     * Le journal ne doit jamais faire échouer l'action journalisée : une base indisponible
     * empêcherait sinon d'émettre une facture.
     */
    @Test
    @DisplayName("Un échec d'écriture est absorbé par le writer")
    void writeFailureIsSwallowed() {
        doThrow(new org.springframework.dao.DataAccessResourceFailureException("base indisponible"))
                .when(auditLogRepository).save(any());
        AuditLogWriter writer = new AuditLogWriter(auditLogRepository);

        assertThatCode(() -> writer.persist(AuditLog.builder().action("INVOICE:ISSUED").build()))
                .doesNotThrowAnyException();
    }
}
