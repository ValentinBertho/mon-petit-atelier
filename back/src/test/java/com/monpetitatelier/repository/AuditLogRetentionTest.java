package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AuditLog;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le journal d'audit trace des pièces comptables : il doit tenir 6 ans, quand les traces de
 * connexion (adresses IP) ne gardent qu'un an. Jusqu'au lot 5, tout partait au bout de 90 jours.
 * Et chaque atelier ne lit que son propre journal.
 */
@JpaSliceTest
class AuditLogRetentionTest {

    @Autowired private EntityManager em;
    @Autowired private AuditLogRepository repository;

    private UUID entry(UUID garageId, String action, LocalDateTime createdAt) {
        AuditLog saved = repository.saveAndFlush(AuditLog.builder()
                .garageId(garageId).action(action).detail(action).build());
        // created_at est posé par Hibernate et non modifiable par l'entité : on le recule en SQL.
        em.createNativeQuery("UPDATE audit_logs SET created_at = :at WHERE id = :id")
                .setParameter("at", createdAt).setParameter("id", saved.getId()).executeUpdate();
        em.clear();
        return saved.getId();
    }

    private void purge(LocalDateTime now) {
        repository.deleteByActionPrefixAndCreatedAtBefore("AUTH:", now.minusDays(365));
        repository.deleteByCreatedAtBefore(now.minusYears(6));
    }

    @Test
    @DisplayName("Un règlement de 5 ans est conservé, un de 7 ans est purgé")
    void businessEntriesAreKeptSixYears() {
        LocalDateTime now = LocalDateTime.now();
        UUID garage = UUID.randomUUID();
        UUID fiveYears = entry(garage, "INVOICE:PAYMENT", now.minusYears(5));
        UUID sevenYears = entry(garage, "INVOICE:PAYMENT", now.minusYears(7));
        UUID ninetyOneDays = entry(garage, "QUOTE:ACCEPTED", now.minusDays(91));

        purge(now);

        assertThat(repository.findById(fiveYears)).isPresent();
        assertThat(repository.findById(ninetyOneDays)).isPresent();
        assertThat(repository.findById(sevenYears)).isEmpty();
    }

    @Test
    @DisplayName("Une trace de connexion de plus d'un an est purgée, une récente est conservée")
    void loginEntriesAreKeptOneYear() {
        LocalDateTime now = LocalDateTime.now();
        UUID old = entry(null, "AUTH:LOGIN_SUCCESS", now.minusDays(400));
        UUID recent = entry(null, "AUTH:LOGIN_FAILED", now.minusDays(200));

        purge(now);

        assertThat(repository.findById(old)).isEmpty();
        assertThat(repository.findById(recent)).isPresent();
    }

    @Test
    @DisplayName("Le journal d'un atelier ne contient pas l'activité d'un autre")
    void activityIsScopedToTheGarage() {
        LocalDateTime now = LocalDateTime.now();
        UUID martin = UUID.randomUUID();
        UUID dupont = UUID.randomUUID();
        entry(martin, "QUOTE:CREATED", now);
        entry(martin, "INVOICE:ISSUED", now);
        entry(dupont, "QUOTE:CREATED", now);
        entry(null, "AUTH:LOGIN_SUCCESS", now);

        assertThat(repository.findByGarageIdOrderByCreatedAtDesc(martin, PageRequest.of(0, 50)))
                .extracting(AuditLog::getGarageId).containsOnly(martin).hasSize(2);
        assertThat(repository.findByGarageIdAndActionStartingWithOrderByCreatedAtDesc(
                martin, "QUOTE:", PageRequest.of(0, 50)))
                .extracting(AuditLog::getAction).containsExactly("QUOTE:CREATED");
    }
}
