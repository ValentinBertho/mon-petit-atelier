package com.monpetitatelier.repository;

import com.monpetitatelier.dto.response.ClientMatchResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.service.ClientLookupService;
import com.monpetitatelier.util.WorkshopClock;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Un client déjà connu est reconnu, quelle que soit la façon de l'écrire, et jamais dans un autre atelier. */
@JpaSliceTest
@Import(ClientLookupService.class)
class ClientLookupTest {

    @Autowired private EntityManager em;
    @Autowired private ClientLookupService service;

    private Garage garage;
    private Client julie;
    private Vehicle car;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        julie = client(garage, "Hélène", "Le Goff", "06 12 34 56 78");
        car = em.merge(JpaTestFixtures.vehicle(garage, julie, "AA-123-BB"));

        Garage other = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));
        Client elsewhere = client(other, "Paul", "Morel", "07 00 00 00 01");
        em.merge(JpaTestFixtures.vehicle(other, elsewhere, "ZZ-999-ZZ"));
        em.flush();
    }

    private Client client(Garage owner, String firstName, String lastName, String phone) {
        Client client = em.merge(JpaTestFixtures.client(owner, firstName, lastName));
        client.setPhone(phone);
        client.getGarages().add(owner);
        return client;
    }

    @Test
    void findsAClientByNamePhoneOrPlate() {
        for (String query : new String[]{"helene", "le goff hel", "0612345678", "06.12.34", "aa123", "AA-123-BB"}) {
            assertThat(service.lookup(garage.getId(), query)).as(query)
                    .extracting(ClientMatchResponse::getClientId).containsExactly(julie.getId());
        }
        assertThat(service.lookup(garage.getId(), "aa123").get(0).getMatchedVehicleId()).isEqualTo(car.getId());
        assertThat(service.lookup(garage.getId(), "h")).isEmpty();
    }

    @Test
    void neverShowsTheClientOfAnotherWorkshop() {
        assertThat(service.lookup(garage.getId(), "morel")).isEmpty();
        assertThat(service.findKnown(garage.getId(), "Paul Morel", "0700000001", "ZZ-999-ZZ")).isEmpty();
    }

    @Test
    void recognisesTheSamePersonFromTheSurestClue() {
        assertThat(service.findKnown(garage.getId(), "Autre Nom", null, "aa 123 bb"))
                .extracting(ClientMatchResponse::getReason).containsExactly("PLATE");
        assertThat(service.findKnown(garage.getId(), "Autre Nom", "+33 6 12 34 56 78", null))
                .extracting(ClientMatchResponse::getReason).containsExactly("PHONE");
        assertThat(service.findKnown(garage.getId(), "LE GOFF Helene", "0699999999", null))
                .extracting(ClientMatchResponse::getReason).containsExactly("NAME");
        assertThat(service.findKnown(garage.getId(), "Autre Nom", "0699999999", "CC-456-DD")).isEmpty();
    }

    @Test
    void givesTheAppointmentOfTheDayOnly() {
        LocalDateTime noon = WorkshopClock.now().toLocalDate().atTime(12, 0);
        appointment(noon.plusDays(1), AppointmentStatus.CONFIRMED);
        appointment(noon.minusHours(1), AppointmentStatus.CANCELLED);
        assertThat(service.lookup(garage.getId(), "le goff").get(0).getAppointment()).isNull();

        Appointment today = appointment(noon, AppointmentStatus.PENDING);
        assertThat(service.lookup(garage.getId(), "le goff").get(0).getAppointment().id()).isEqualTo(today.getId());
    }

    private Appointment appointment(LocalDateTime start, AppointmentStatus status) {
        Appointment appointment = Appointment.builder().garage(garage).client(julie).vehicle(car)
                .status(status).startTime(start).endTime(start.plusHours(1)).build();
        em.persist(appointment);
        em.flush();
        return appointment;
    }
}
