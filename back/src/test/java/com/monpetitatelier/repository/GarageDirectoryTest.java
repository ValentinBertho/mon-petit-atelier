package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageModuleEntity;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.GarageType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Recherche d'ateliers du portail client : seuls les ateliers qui ont accepté d'apparaître dans
 * l'annuaire, actifs et avec le module Agenda. Et sélection des ateliers à localiser.
 */
@JpaSliceTest
class GarageDirectoryTest {

    @Autowired private EntityManager em;
    @Autowired private GarageRepository garageRepository;

    private Garage listed;

    @BeforeEach
    void setUp() {
        listed = garage("Garage Martin & Fils", "martin", "Vannes", true, true, true);
        garage("Auto Service Dupont", "dupont", "Vannes", false, true, true);       // pas d'accord
        garage("Garage Fermé", "ferme", "Vannes", true, false, true);              // désactivé
        garage("Atelier Sans Agenda", "sans-agenda", "Vannes", true, true, false); // pas de module Agenda
        em.flush();
    }

    @Test
    @DisplayName("Seul l'atelier qui a donné son accord, actif et avec l'agenda, est listé")
    void onlyListedGaragesAreSearchable() {
        List<Garage> found = garageRepository.searchDirectory("%", "", true, GarageType.AUTO);
        assertThat(found).extracting(Garage::getSlug).containsExactly("martin");
    }

    @Test
    @DisplayName("Filtres : nom ou ville, ville exacte, type d'atelier")
    void filters() {
        assertThat(garageRepository.searchDirectory("%martin%", "", true, GarageType.AUTO)).hasSize(1);
        assertThat(garageRepository.searchDirectory("%vannes%", "", true, GarageType.AUTO)).hasSize(1);
        assertThat(garageRepository.searchDirectory("%lorient%", "", true, GarageType.AUTO)).isEmpty();
        assertThat(garageRepository.searchDirectory("%", "vannes", true, GarageType.AUTO)).hasSize(1);
        assertThat(garageRepository.searchDirectory("%", "lorient", true, GarageType.AUTO)).isEmpty();
        assertThat(garageRepository.searchDirectory("%", "", false, GarageType.AUTO)).hasSize(1);
        assertThat(garageRepository.searchDirectory("%", "", false, GarageType.CYCLE)).isEmpty();
    }

    @Test
    @DisplayName("Moteurs de recherche : ateliers actifs avec prestations et horaires, ni essai ni démonstration")
    void onlyRealPagesAreIndexable() {
        for (String slug : List.of("martin", "dupont", "ferme", "essai", "atelier-demo", "sans-horaires")) {
            Garage g = garageRepository.findBySlug(slug)
                    .orElseGet(() -> garage(slug, slug, "Vannes", false, true, true));
            g.setDemo(slug.equals("essai"));
            em.persist(GarageService.builder().garage(g).name("Vidange").durationMinutes(60)
                    .tvaRate(new BigDecimal("20.00")).active(true).bookable(!slug.equals("dupont")).build());
            if (!slug.equals("sans-horaires")) {
                em.persist(Availability.builder().garage(g).dayOfWeek(DayOfWeekFlag.MONDAY).startTime(LocalTime.of(8, 0))
                        .endTime(LocalTime.of(12, 0)).slotDurationMinutes(30).active(true).build());
            }
        }
        em.flush();

        assertThat(garageRepository.findIndexable(List.of("atelier-demo"), "")).extracting(Garage::getSlug)
                .containsExactly("martin");
        assertThat(garageRepository.findIndexable(List.of("atelier-demo"), "martin")).hasSize(1);
        assertThat(garageRepository.findIndexable(List.of("atelier-demo"), "dupont")).isEmpty();
    }

    @Test
    @DisplayName("À localiser : sans position, jamais tenté ou tenté il y a plus d'un jour")
    void garagesToGeocode() {
        LocalDateTime now = LocalDateTime.now();
        Garage located = garage("Garage Localisé", "localise", "Lorient", true, true, true);
        located.setLatitude(47.75);
        located.setLongitude(-3.37);
        located.setGeocodedAt(now);
        Garage triedToday = garage("Garage Introuvable", "introuvable", "Lorient", true, true, true);
        triedToday.setGeocodedAt(now.minusHours(2));
        Garage triedLongAgo = garage("Garage À Retenter", "retenter", "Lorient", true, true, true);
        triedLongAgo.setGeocodedAt(now.minusDays(2));
        Garage noAddress = garage("Garage Sans Adresse", "sans-adresse", null, true, true, true);
        em.flush();

        List<UUID> ids = garageRepository.findIdsToGeocode(now.minusHours(24), PageRequest.of(0, 50));

        assertThat(ids).contains(listed.getId(), triedLongAgo.getId())
                .doesNotContain(located.getId(), triedToday.getId(), noAddress.getId());
    }

    private Garage garage(String name, String slug, String city, boolean directoryListed,
                          boolean active, boolean booking) {
        Garage g = JpaTestFixtures.garage(name, slug);
        g.setCity(city);
        g.setDirectoryListed(directoryListed);
        g.setActive(active);
        g = em.merge(g);
        em.persist(GarageModuleEntity.builder().garage(g).module(GarageModule.BOOKING).enabled(booking).build());
        return g;
    }
}
