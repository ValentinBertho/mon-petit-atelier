package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.ClosureDay;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.AvailabilityService;
import com.monpetitatelier.service.ClosureDayService;
import com.monpetitatelier.service.GarageManagementService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Écritures inter-ateliers : un utilisateur du garage Martin, sur ses propres routes, glisse
 * l'identifiant d'un objet du garage Dupont.
 *
 * <p>Le cas réel de l'audit du 10/11/2026 : les identifiants des horaires d'ouverture sont publiés
 * par {@code GET /public/garages/{slug}}. Avant correctif, {@code DELETE
 * /garages/{martin}/availabilities/{idDupont}} répondait 204 et vidait la page de réservation du
 * concurrent ; {@code PATCH /garages/{martin}/mechanics/{idQuelconque}/toggle-status} désactivait
 * n'importe quel compte de la plateforme, admin compris.
 *
 * <p>Chaque cas vérifie aussi que l'atelier propriétaire, lui, atteint bien l'objet : sans ce
 * contrôle, un test qui ne trouve rien ne prouverait rien.
 */
@JpaSliceTest
@Import({AvailabilityService.class, ClosureDayService.class, GarageManagementService.class})
class CrossGarageWriteIsolationTest {

    @Autowired private EntityManager em;
    @Autowired private AvailabilityService availabilityService;
    @Autowired private ClosureDayService closureDayService;
    @Autowired private GarageManagementService garageManagementService;
    @MockBean private AuditLogService auditLogService;
    @Autowired private AvailabilityRepository availabilityRepository;
    @Autowired private ClosureDayRepository closureDayRepository;
    @Autowired private UserRepository userRepository;

    private Garage martin;
    private Garage dupont;

    @BeforeEach
    void setUp() {
        martin = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        dupont = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));
        em.flush();
    }

    @Test
    @DisplayName("Les horaires d'un atelier ne se suppriment pas depuis un autre")
    void availabilityOfAnotherGarageCannotBeDeleted() {
        Availability dupontMonday = em.merge(availability(dupont));
        em.flush();

        assertThatThrownBy(() -> availabilityService.deleteAvailability(dupontMonday.getId(), martin.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(availabilityRepository.findById(dupontMonday.getId())).isPresent();

        availabilityService.deleteAvailability(dupontMonday.getId(), dupont.getId());
        assertThat(availabilityRepository.findById(dupontMonday.getId())).isEmpty();
    }

    @Test
    @DisplayName("Les horaires d'un atelier ne se modifient pas depuis un autre")
    void availabilityOfAnotherGarageCannotBeUpdated() {
        Availability dupontMonday = em.merge(availability(dupont));
        em.flush();
        Availability closedAllDay = Availability.builder().startTime(LocalTime.of(23, 0)).build();

        assertThatThrownBy(() -> availabilityService.updateAvailability(dupontMonday.getId(), martin.getId(), closedAllDay))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(availabilityRepository.findById(dupontMonday.getId()))
                .get().extracting(Availability::getStartTime).isEqualTo(LocalTime.of(8, 0));

        Availability updated = availabilityService.updateAvailability(dupontMonday.getId(), dupont.getId(), closedAllDay);
        assertThat(updated.getStartTime()).isEqualTo(LocalTime.of(23, 0));
    }

    @Test
    @DisplayName("Les jours de fermeture d'un atelier ne se touchent pas depuis un autre")
    void closureDayOfAnotherGarageIsUnreachable() {
        ClosureDay dupontHoliday = em.merge(ClosureDay.builder()
                .garage(dupont).closureDate(LocalDate.of(2026, 12, 25)).reason("Noël").build());
        em.flush();

        assertThatThrownBy(() -> closureDayService.deleteClosureDay(dupontHoliday.getId(), martin.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> closureDayService.updateClosureDay(dupontHoliday.getId(), martin.getId(),
                ClosureDay.builder().reason("x").build()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> closureDayService.getClosureDayById(dupontHoliday.getId(), martin.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(closureDayRepository.findById(dupontHoliday.getId())).isPresent();

        closureDayService.deleteClosureDay(dupontHoliday.getId(), dupont.getId());
        assertThat(closureDayRepository.findById(dupontHoliday.getId())).isEmpty();
    }

    @Test
    @DisplayName("Une prestation d'un autre atelier ne sert pas à prendre rendez-vous")
    void serviceOfAnotherGarageIsUnreachable() {
        GarageService dupontService = em.merge(GarageService.builder()
                .garage(dupont).name("Vidange").durationMinutes(45)
                .estimatedPrice(new BigDecimal("89.00")).active(true).build());
        em.flush();

        assertThatThrownBy(() -> garageManagementService.getServiceById(dupontService.getId(), martin.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(garageManagementService.getServiceById(dupontService.getId(), dupont.getId()).getName())
                .isEqualTo("Vidange");
    }

    @Test
    @DisplayName("Seul un mécanicien de l'atelier est atteignable par la gestion des mécaniciens")
    void onlyMechanicsOfTheGarageAreReachable() {
        User martinMechanic = em.merge(user("lucas@martin.fr", UserRole.MECHANIC, martin));
        User martinOwner = em.merge(user("pierre@martin.fr", UserRole.GARAGE_OWNER, martin));
        User dupontMechanic = em.merge(user("alex@dupont.fr", UserRole.MECHANIC, dupont));
        User admin = em.merge(user("admin@plateforme.fr", UserRole.ADMIN, null));
        em.flush();

        assertThat(userRepository.findByIdAndGarageIdAndRole(martinMechanic.getId(), martin.getId(), UserRole.MECHANIC))
                .isPresent();
        // Le patron de l'atelier, un mécanicien d'ailleurs et l'admin restent hors d'atteinte.
        assertThat(userRepository.findByIdAndGarageIdAndRole(martinOwner.getId(), martin.getId(), UserRole.MECHANIC))
                .isEmpty();
        assertThat(userRepository.findByIdAndGarageIdAndRole(dupontMechanic.getId(), martin.getId(), UserRole.MECHANIC))
                .isEmpty();
        assertThat(userRepository.findByIdAndGarageIdAndRole(admin.getId(), martin.getId(), UserRole.MECHANIC))
                .isEmpty();
    }

    private static Availability availability(Garage garage) {
        return Availability.builder()
                .garage(garage)
                .dayOfWeek(DayOfWeekFlag.MONDAY)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(18, 0))
                .slotDurationMinutes(30)
                .maxConcurrentAppointments(1)
                .active(true)
                .build();
    }

    private static User user(String email, UserRole role, Garage garage) {
        return User.builder()
                .email(email)
                .password("{noop}x")
                .firstName("Prénom")
                .lastName("Nom")
                .role(role)
                .enabled(true)
                .garage(garage)
                .build();
    }
}
