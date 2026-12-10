package com.monpetitatelier.repository;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.EmailQueueStatus;
import com.monpetitatelier.service.admin.AccountHealthService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Score de santé et frise d'un atelier, calculés en base (requêtes portables H2 / PostgreSQL). */
@JpaSliceTest
@Import(AccountHealthService.class)
class AccountHealthTest {

    @Autowired private EntityManager em;
    @Autowired private AccountHealthService service;
    @Autowired private StaffActivityDayRepository activityDays;

    private Garage garage;

    @BeforeEach
    void setUp() {
        Garage g = JpaTestFixtures.garage("Garage du Port", "garage-du-port");
        g.setSiret("12345678900011");
        g.setMediatorName("CM2C");
        garage = em.merge(g);
        Client client = em.merge(JpaTestFixtures.client(garage, "Camille", "Durand"));
        em.persist(JpaTestFixtures.invoice(garage, client, "FA-1"));
        activityDays.save(StaffActivityDay.builder().userId(UUID.randomUUID())
                .garageId(garage.getId()).activityDay(LocalDate.now()).build());
        em.persist(EmailQueue.builder().garageId(garage.getId()).recipient("x@example.com")
                .subject("s").body("b").status(EmailQueueStatus.FAILED).build());
        em.persist(UserFeedback.builder().type("bug").subject("Le PDF ne s'ouvre pas").message("…")
                .garageId(garage.getId()).build());
        em.persist(AdminGarageNote.builder().garageId(garage.getId()).body("Appelé, rappeler lundi").authorName("Anne").build());
        em.flush();
    }

    private AccountHealthService.Reason reason(AccountHealthService.Score s, String key) {
        return s.reasons().stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Chaque raison du score est lue en base et expliquée")
    void scoreReasons() {
        AccountHealthService.Score s = service.score(garage.getId());

        assertThat(s.unavailable()).isEmpty();
        assertThat(s.reasons()).hasSize(7);
        assertThat(reason(s, "activity").points()).isEqualTo(10);           // 1 jour sur 7
        assertThat(reason(s, "documents").points()).isEqualTo(10);          // 1 document
        assertThat(reason(s, "onboarding").ok()).isTrue();
        assertThat(reason(s, "booking").detail()).isEqualTo("Module Agenda coupé");
        assertThat(reason(s, "legal").ok()).isTrue();
        assertThat(reason(s, "emails").detail()).isEqualTo("1 e-mail en échec en 30 jours");
        assertThat(reason(s, "feedback").detail()).isEqualTo("1 retour non traité");
        // 10 + 10 + 15 + 0 + 10 + 0 + 0 = 45 sur 100
        assertThat(s.score()).isEqualTo(45);
        assertThat(service.scores()).extracting(AccountHealthService.Score::garageId).contains(garage.getId());
    }

    @Test
    @DisplayName("La frise reprend l'ouverture, la première facture, les notes et les retours")
    void timeline() {
        AccountHealthService.Timeline t = service.timeline(garage.getId());

        assertThat(t.unavailable()).isEmpty();
        assertThat(t.events()).extracting(AccountHealthService.TimelineEvent::kind)
                .contains("opened", "first_invoice", "first_login", "note", "feedback");
        assertThat(t.events()).extracting(AccountHealthService.TimelineEvent::text)
                .contains("Note de Anne : Appelé, rappeler lundi", "Retour envoyé : Le PDF ne s'ouvre pas");
    }
}
