package com.monpetitatelier.repository;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.admin.AccountFollowUpService;
import com.monpetitatelier.service.admin.CockpitScope;
import com.monpetitatelier.service.admin.FollowUpAutomationService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Relances automatiques : coupées par défaut, une fois par atelier, seulement les ateliers récents. */
@JpaSliceTest
@Import({FollowUpAutomationService.class, CockpitScope.class})
class FollowUpAutomationTest {

    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private FollowUpAutomationService service;
    @Autowired private AdminFollowUpRuleRepository rules;
    @Autowired private AdminFollowUpSendRepository sends;
    @MockBean private AccountFollowUpService followUpService;
    @MockBean private AdminInboxService inboxService;
    @MockBean private AuditLogService auditLogService;

    private Garage fresh;
    private Garage old;

    @BeforeEach
    void setUp() {
        Garage f = JpaTestFixtures.garage("Garage Neuf", "garage-neuf");
        f.setOnboardingCompleted(false);
        fresh = em.merge(f);
        Garage o = JpaTestFixtures.garage("Garage Ancien", "garage-ancien");
        o.setOnboardingCompleted(false);
        old = em.merge(o);
        em.flush();
        backdate(fresh, 10);   // ouvert il y a 10 jours : visé (3 j sans connexion, 7 j sans démarrage)
        backdate(old, 200);    // ouvert il y a 200 jours : hors fenêtre, jamais relancé d'un coup
        rules.save(AdminFollowUpRule.builder().ruleKey(AdminFollowUpRule.NEVER_CONNECTED).templateKey("welcome").build());
        rules.save(AdminFollowUpRule.builder().ruleKey(AdminFollowUpRule.ONBOARDING_PENDING).templateKey("onboarding_help").build());

        AdminConversation conversation = new AdminConversation();
        conversation.setId(UUID.randomUUID());
        when(followUpService.sendTemplate(any(), anyString(), any(), any(), any())).thenReturn(conversation);
        AdminMessage message = new AdminMessage();
        message.setStatus(AdminMessageStatus.SENT);
        when(inboxService.messages(any())).thenReturn(List.of(message));
    }

    private void backdate(Garage g, int days) {
        jdbc.update("UPDATE garages SET created_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusDays(days)), g.getId());
    }

    @Test
    @DisplayName("Une règle est coupée par défaut : rien ne part")
    void offByDefault() {
        assertThat(rules.findAll()).noneMatch(AdminFollowUpRule::isEnabled);
        assertThat(service.run()).isZero();
        verifyNoInteractions(followUpService);
    }

    @Test
    @DisplayName("Activée, la règle écrit aux ateliers récents seulement, et une seule fois")
    void sendsOnce() {
        AdminFollowUpRule rule = rules.findByRuleKey(AdminFollowUpRule.NEVER_CONNECTED).orElseThrow();
        rule.setEnabled(true);
        rules.save(rule);

        assertThat(service.run()).isEqualTo(1);
        verify(followUpService).sendTemplate(eq(fresh.getId()), eq("welcome"), isNull(), isNull(), isNull());
        verify(followUpService, never()).sendTemplate(eq(old.getId()), anyString(), any(), any(), any());

        assertThat(service.run()).isZero();
        verify(followUpService, times(1)).sendTemplate(any(), anyString(), any(), any(), any());
        assertThat(sends.existsByRuleKeyAndGarageId(AdminFollowUpRule.NEVER_CONNECTED, fresh.getId())).isTrue();
    }

    @Test
    @DisplayName("Un atelier qui s'est connecté n'est pas relancé pour « jamais connecté »")
    void connectedGarageSkipped() {
        em.persist(StaffActivityDay.builder().userId(UUID.randomUUID()).garageId(fresh.getId())
                .activityDay(LocalDateTime.now().toLocalDate()).build());
        em.flush();
        AdminFollowUpRule rule = rules.findByRuleKey(AdminFollowUpRule.NEVER_CONNECTED).orElseThrow();
        rule.setEnabled(true);
        rules.save(rule);

        assertThat(service.run()).isZero();
    }
}
