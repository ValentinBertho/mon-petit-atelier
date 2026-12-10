package com.monpetitatelier.service.admin;

import com.monpetitatelier.util.RouteTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Ce que le cockpit garde et affiche : routes sans identifiant, fil en phrases, semaines. */
class CockpitTextTest {

    @Test
    @DisplayName("Une route sans modèle perd ses identifiants, jetons et paramètres")
    void routeTemplateDropsIdentifiers() {
        assertThat(RouteTemplate.fromPath(
                "/api/garages/3f2a9c1e-5b7d-4e8a-9c21-7d4e5f6a8b90/quotes/42?search=Durand"))
                .isEqualTo("/api/garages/{id}/quotes/{id}");
        assertThat(RouteTemplate.fromPath("/public/magic-link/aB3dE5fG7hJ9kL1mN3pQ"))
                .isEqualTo("/public/magic-link/{id}");
        assertThat(RouteTemplate.fromPath("/public/garages/garage-des-tilleuls"))
                .isEqualTo("/public/garages/garage-des-tilleuls");
    }

    @Test
    @DisplayName("Le fil met les actions en phrases, au singulier et au pluriel")
    void feedSentences() {
        var quotes = FeedPhrasebook.phraseFor("QUOTE:CREATED");
        assertThat(FeedPhrasebook.sentence("Garage Martin", quotes, 3)).isEqualTo("Garage Martin : 3 devis créés");
        assertThat(FeedPhrasebook.sentence("Garage Martin", FeedPhrasebook.phraseFor("INVOICE:ISSUED"), 1))
                .isEqualTo("Garage Martin : 1 facture émise");
        assertThat(FeedPhrasebook.sentence(null, FeedPhrasebook.phraseFor("AUTH:LOGIN_FAILED"), 4))
                .isEqualTo("4 échecs de connexion");
        assertThat(FeedPhrasebook.phraseFor("AUTH:LOGIN_SUCCESS")).isNull();
        assertThat(FeedPhrasebook.phraseFor("QUOTE:STATUS_CHANGED")).isNull();
    }

    @Test
    @DisplayName("Semaines glissantes : J-6 à J pour la semaine en cours, la plus récente en dernier")
    void weeklyBuckets() {
        LocalDate today = LocalDate.of(2026, 12, 10);
        double[] series = WeeklySeries.sum(today, Map.of(
                today, 2, today.minusDays(6), 1, today.minusDays(7), 5, today.minusDays(84), 9));
        assertThat(series[11]).isEqualTo(3);
        assertThat(series[10]).isEqualTo(5);
        assertThat(series[0]).isZero();

        UUID a = UUID.randomUUID();
        UUID demo = UUID.randomUUID();
        double[] distinct = WeeklySeries.distinct(today, List.of(
                new WeeklySeries.DayGarage(today, a), new WeeklySeries.DayGarage(today.minusDays(2), a),
                new WeeklySeries.DayGarage(today, demo)), Set.of(demo));
        assertThat(distinct[11]).isEqualTo(1);
    }
}
