package com.monpetitatelier.repository;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import com.monpetitatelier.service.admin.CockpitScope;
import com.monpetitatelier.service.admin.GrowthService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Origine des inscriptions et entonnoir des essais, lus en base (requêtes portables H2 / PostgreSQL). */
@JpaSliceTest
@Import({GrowthService.class, CockpitScope.class})
class GrowthServiceTest {

    @Autowired private EntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GrowthService service;

    private WorkshopCreationRequest request(String email, String referral, String campaign, String token) {
        return WorkshopCreationRequest.builder().workshopName("Atelier").contactFirstName("A").contactLastName("B")
                .email(email).status(WorkshopRequestStatus.APPROVED)
                .referral(referral).campaign(campaign).trialToken(token).build();
    }

    @Test
    @DisplayName("Par origine : demandes, ateliers ouverts, actifs à 30 jours ; par campagne")
    @SuppressWarnings("unchecked")
    void origins() {
        Garage opened = em.merge(JpaTestFixtures.garage("Garage du Port", "garage-du-port"));
        em.persist(User.builder().email("Gerant@Port.fr").password("{noop}x").firstName("P").lastName("N")
                .role(UserRole.GARAGE_OWNER).enabled(true).garage(opened).build());
        em.persist(request("gerant@port.fr", "word_of_mouth", "salon-rennes", null));
        em.persist(request("autre@test.fr", "word_of_mouth", null, null));
        em.persist(request("sans@test.fr", null, null, null));
        em.flush();
        LocalDateTime openedAt = LocalDateTime.now().minusDays(40);
        jdbc.update("UPDATE garages SET created_at = ? WHERE id = ?", Timestamp.valueOf(openedAt), opened.getId());
        em.persist(StaffActivityDay.builder().userId(UUID.randomUUID()).garageId(opened.getId())
                .activityDay(openedAt.toLocalDate().plusDays(28)).build());
        em.flush();

        Map<String, Object> o = service.origins();
        assertThat(o.get("total")).isEqualTo(3);
        List<Map<String, Object>> referrals = (List<Map<String, Object>>) o.get("referrals");
        Map<String, Object> word = referrals.stream().filter(r -> "word_of_mouth".equals(r.get("key"))).findFirst().orElseThrow();
        assertThat(word).containsEntry("requests", 2L).containsEntry("opened", 1L).containsEntry("activeAt30Days", 1L);
        assertThat(referrals).anyMatch(r -> "Non renseignée".equals(r.get("label")));
        assertThat((List<Map<String, Object>>) o.get("campaigns")).singleElement()
                .satisfies(c -> assertThat(c).containsEntry("key", "salon-rennes").containsEntry("requests", 1L));
    }

    @Test
    @DisplayName("Essais : utilisés, suivis d'une demande, ateliers actifs, par type")
    @SuppressWarnings("unchecked")
    void trials() {
        Garage real = em.merge(JpaTestFixtures.garage("Garage Réel", "garage-reel"));
        em.persist(User.builder().email("vrai@test.fr").password("{noop}x").firstName("P").lastName("N")
                .role(UserRole.GARAGE_OWNER).enabled(true).garage(real).build());
        em.persist(DemoTrial.builder().trialToken("tokenaaaaaaaaaaaaaaa").garageType("AUTO").used(true).build());
        em.persist(DemoTrial.builder().trialToken("tokenbbbbbbbbbbbbbbb").garageType("AUTO").used(false).build());
        Garage live = em.merge(JpaTestFixtures.garage("Essai en cours", "essai-en-cours"));
        em.persist(DemoTrial.builder().trialToken("tokencccccccccccccccc").garageType("CYCLE").garageId(live.getId()).used(false).build());
        em.persist(DemoTrial.builder().trialToken("tokendddddddddddddddd").garageType("CYCLE").used(false).build());
        em.flush();
        // Essai en cours : un devis créé par le visiteur est journalisé avec l'atelier.
        jdbc.update("INSERT INTO audit_logs (id, garage_id, action, entity_type, created_at) VALUES (?, ?, 'QUOTE:CREATED', 'Quote', ?)",
                UUID.randomUUID(), live.getId(), Timestamp.valueOf(LocalDateTime.now().plusSeconds(5)));
        em.persist(request("vrai@test.fr", "search", null, "tokenaaaaaaaaaaaaaaa"));
        em.persist(StaffActivityDay.builder().userId(UUID.randomUUID()).garageId(real.getId())
                .activityDay(LocalDate.now()).build());
        em.flush();

        Map<String, Object> t = service.trials();
        Map<String, Object> total = (Map<String, Object>) t.get("total");
        assertThat(total).containsEntry("trials", 4L).containsEntry("used", 2L)
                .containsEntry("requests", 1L).containsEntry("activeGarages", 1L);
        List<Map<String, Object>> byType = (List<Map<String, Object>>) t.get("byType");
        assertThat(byType).anySatisfy(r -> assertThat(r).containsEntry("key", "CYCLE").containsEntry("trials", 2L).containsEntry("used", 1L));
    }
}
