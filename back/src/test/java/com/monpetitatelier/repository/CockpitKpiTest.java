package com.monpetitatelier.repository;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import com.monpetitatelier.service.admin.CockpitKpiService;
import com.monpetitatelier.service.admin.CockpitScope;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Indicateurs du cockpit sur une vraie base : les ateliers d'essai et de démonstration ne
 * comptent pas, une semaine va du jour J-6 au jour J, un brouillon de facture n'est pas émis.
 */
@JpaSliceTest
@Import({CockpitKpiService.class, CockpitScope.class})
class CockpitKpiTest {

    @Autowired private EntityManager em;
    @Autowired private CockpitKpiService service;
    @Autowired private ServerErrorRepository serverErrors;
    @Autowired private StaffActivityDayRepository activityDays;

    private Garage real;
    private Garage trial;
    private Garage seed;

    @BeforeEach
    void setUp() {
        real = em.merge(JpaTestFixtures.garage("Garage du Port", "garage-du-port"));
        Garage trialGarage = JpaTestFixtures.garage("Essai", "essai-abc");
        trialGarage.setDemo(true);
        trial = em.merge(trialGarage);
        seed = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        Client client = em.merge(JpaTestFixtures.client(real, "Camille", "Durand"));
        Client trialClient = em.merge(JpaTestFixtures.client(trial, "Léa", "Martin"));

        em.persist(JpaTestFixtures.invoice(real, client, "FA-1"));                       // cette semaine
        Invoice lastWeek = JpaTestFixtures.invoice(real, client, "FA-2");
        lastWeek.setIssueDate(LocalDate.now().minusDays(8));
        lastWeek.setTotalTtc(new BigDecimal("60.00"));
        em.persist(lastWeek);                                                             // semaine d'avant
        Invoice draft = JpaTestFixtures.invoice(real, client, null);
        draft.setStatus(InvoiceStatus.DRAFT);
        em.persist(draft);                                                                // brouillon : pas émis
        em.persist(JpaTestFixtures.invoice(trial, trialClient, "FA-ESSAI"));              // atelier d'essai

        activityDays.save(StaffActivityDay.builder().userId(UUID.randomUUID())
                .garageId(real.getId()).activityDay(LocalDate.now()).build());
        activityDays.save(StaffActivityDay.builder().userId(UUID.randomUUID())
                .garageId(seed.getId()).activityDay(LocalDate.now()).build());

        em.persist(WorkshopCreationRequest.builder().workshopName("Atelier Neuf")
                .contactFirstName("Paul").contactLastName("Roux").email("paul@example.fr")
                .status(WorkshopRequestStatus.PENDING).build());
        serverErrors.save(ServerError.builder().statusCode(500).route("/garages/{garageId}/quotes").build());
        em.flush();
    }

    private Map<String, Object> kpi(String key) {
        List<Map<String, Object>> all = service.indicators();
        return all.stream().filter(k -> key.equals(k.get("key"))).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Montant facturé : factures émises des ateliers réels, semaine en cours et précédente")
    void invoicedAmount() {
        Map<String, Object> k = kpi("invoices_issued");
        assertThat(k.get("error")).isNull();
        assertThat(k.get("value")).isEqualTo(120.0);
        assertThat(k.get("previous")).isEqualTo(60.0);
        assertThat(k.get("secondary")).isEqualTo("1 facture émise");
        assertThat((double[]) k.get("series")).hasSize(12);
    }

    @Test
    @DisplayName("Ateliers actifs et démarrés : essai et démonstration exclus")
    void demoGaragesAreExcluded() {
        assertThat(kpi("active_garages").get("value")).isEqualTo(1.0);
        assertThat(kpi("started_garages").get("value")).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Demandes d'atelier et erreurs serveur de la semaine")
    void requestsAndErrors() {
        assertThat(kpi("workshop_requests").get("value")).isEqualTo(1.0);
        assertThat(kpi("server_errors").get("value")).isEqualTo(1.0);
        assertThat(kpi("server_errors").get("better")).isEqualTo("down");
    }

    @Test
    @DisplayName("Une cible se règle, se relit et se retire")
    void targets() {
        service.setTarget("active_garages", new BigDecimal("10"), "admin@example.fr");
        assertThat((BigDecimal) kpi("active_garages").get("target")).isEqualByComparingTo("10");
        service.setTarget("active_garages", null, "admin@example.fr");
        assertThat(kpi("active_garages").get("target")).isNull();
    }
}
