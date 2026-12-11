package com.monpetitatelier.service.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountScoreTest {

    private static AccountHealthService.Facts healthy() {
        AccountHealthService.Facts f = new AccountHealthService.Facts();
        f.activeDays = 4;
        f.documents30 = 25L;
        f.onboardingDone = true;
        f.hasHours = true;
        f.bookingModule = true;
        f.legalComplete = true;
        f.mediator = true;
        f.failedEmails30 = 0L;
        f.openFeedback = 0L;
        return f;
    }

    @Test
    @DisplayName("Un atelier qui coche tout a 100")
    void full() {
        assertThat(AccountHealthService.score(UUID.randomUUID(), healthy(), List.of()).score()).isEqualTo(100);
    }

    @Test
    @DisplayName("Chaque raison retire ses points et le dit")
    void eachReason() {
        AccountHealthService.Facts f = healthy();
        f.activeDays = 0;
        f.documents30 = 0L;
        f.onboardingDone = false;
        f.hasHours = false;
        f.mediator = false;
        f.failedEmails30 = 3L;
        f.openFeedback = 2L;
        AccountHealthService.Score s = AccountHealthService.score(UUID.randomUUID(), f, List.of());

        assertThat(s.score()).isZero();
        assertThat(s.reasons()).extracting(AccountHealthService.Reason::detail).containsExactly(
                "Personne de l'atelier n'est venu en 7 jours",
                "Aucun RDV, devis, OR ni facture",
                "Assistant de démarrage pas terminé",
                "Aucun horaire : pas de créneau proposé",
                "Médiateur manquant : aucune facture possible",
                "3 e-mails en échec en 30 jours",
                "2 retours non traités");
    }

    @Test
    @DisplayName("Une source illisible n'est pas comptée comme un échec : le score est ramené sur ce qui a été lu")
    void unreadableSourceIsNotZero() {
        AccountHealthService.Facts f = healthy();
        f.documents30 = null;
        AccountHealthService.Score s = AccountHealthService.score(UUID.randomUUID(), f, List.of("Documents"));

        assertThat(s.reasons()).extracting(AccountHealthService.Reason::key).doesNotContain("documents");
        assertThat(s.score()).isEqualTo(100);
        assertThat(s.unavailable()).containsExactly("Documents");
    }
}
