package com.monpetitatelier.repository;

import com.monpetitatelier.dto.response.BookingMatchResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.InternalNote;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.NoteEntityType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.BookingMatchService;
import com.monpetitatelier.service.ClosureDayService;
import com.monpetitatelier.service.InternalNoteService;
import com.monpetitatelier.util.WorkshopClock;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Rapprocher la personne qui a réservé en ligne de la fiche que le garage avait déjà. */
@JpaSliceTest
@Import({BookingMatchService.class, AppointmentService.class, ClosureDayService.class, InternalNoteService.class})
class BookingMatchTest {

    @Autowired private EntityManager em;
    @Autowired private BookingMatchService service;
    @Autowired private ClientRepository clients;
    @MockBean private AuditLogService auditLogService;

    private Garage garage;
    /** Fiche importée : ni e-mail, ni espace client. */
    private Client imported;
    /** Fiche née de la réservation. */
    private Client booker;
    private Vehicle car;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage des Tilleuls", "garage-des-tilleuls"));
        imported = client("Camille", "Durand", null, "02 97 00 00 00");
        imported.setNotes("Paie en espèces");
        booker = client("Camille", "Durand-Leroy", "camille@example.fr", "06 12 34 56 78");
        booker.setUser(em.merge(User.builder().email("camille@example.fr").password("x").firstName("Camille")
                .lastName("Durand-Leroy").role(UserRole.CLIENT).enabled(true).build()));
        car = em.merge(JpaTestFixtures.vehicle(garage, imported, "AB-123-CD"));
        GarageService oilChange = em.merge(GarageService.builder().garage(garage).name("Vidange").durationMinutes(60)
                .tvaRate(new BigDecimal("20.00")).active(true).bookable(true).build());
        LocalDateTime start = WorkshopClock.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        appointment = em.merge(Appointment.builder().garage(garage).client(booker).vehicle(car).service(oilChange)
                .declaredVehicle("Peugeot 208 - AB-123-CD").bookedOnline(true).status(AppointmentStatus.PENDING)
                .startTime(start).endTime(start.plusHours(1)).build());
        em.flush();
    }

    @Test
    @DisplayName("« C'est la même personne » : une seule fiche, avec l'e-mail vérifié et tout l'historique")
    void samePerson() {
        Quote oldQuote = em.merge(JpaTestFixtures.quote(garage, imported, car, "DEV-1"));
        em.flush();
        BookingMatchResponse match = service.find(garage.getId(), appointment.getId()).orElseThrow();
        assertThat(match.reason()).isEqualTo("VEHICLE");
        assertThat(match.clientName()).isEqualTo("Camille Durand");
        assertThat(match.samePhone()).isFalse();
        assertThat(match.mergeable()).isTrue();

        service.merge(garage.getId(), appointment.getId(), imported.getId(), null);

        assertThat(clients.findByGarageId(garage.getId())).singleElement().satisfies(kept -> {
            assertThat(kept.getId()).isEqualTo(imported.getId());
            assertThat(kept.getLastName()).isEqualTo("Durand");
            assertThat(kept.getEmail()).isEqualTo("camille@example.fr");
            assertThat(kept.getPhone()).isEqualTo("06 12 34 56 78");
            assertThat(kept.getUser().getEmail()).isEqualTo("camille@example.fr");
            assertThat(kept.getNotes()).isEqualTo("Paie en espèces");
        });
        Appointment moved = em.find(Appointment.class, appointment.getId());
        assertThat(moved.getClient().getId()).isEqualTo(imported.getId());
        assertThat(moved.getDeclaredVehicle()).isNull();
        assertThat(em.find(Quote.class, oldQuote.getId()).getClient().getId()).isEqualTo(imported.getId());
        InternalNote note = em.createQuery("SELECT n FROM InternalNote n", InternalNote.class).getSingleResult();
        assertThat(note.getEntityType()).isEqualTo(NoteEntityType.CLIENT);
        assertThat(note.getEntityId()).isEqualTo(imported.getId());
        assertThat(note.getContent()).contains("Autre nom : Camille Durand-Leroy", "Autre téléphone : 02 97 00 00 00")
                .doesNotContain("Notes de l'autre fiche");
        assertThat(service.find(garage.getId(), appointment.getId())).isEmpty();
    }

    @Test
    @DisplayName("Une facture émise ne change pas de client : c'est la fiche qui en a qui est gardée")
    void issuedInvoicesStayWhereTheyAre() {
        Invoice bookersInvoice = em.merge(JpaTestFixtures.invoice(garage, booker, "FAC-1"));
        em.flush();
        service.merge(garage.getId(), appointment.getId(), imported.getId(), null);
        assertThat(clients.findByGarageId(garage.getId())).singleElement()
                .satisfies(kept -> assertThat(kept.getId()).isEqualTo(booker.getId()));
        assertThat(em.find(Vehicle.class, car.getId()).getClient().getId()).isEqualTo(booker.getId());
        assertThat(em.find(Invoice.class, bookersInvoice.getId()).getClient().getId()).isEqualTo(booker.getId());
        assertThat(em.createQuery("SELECT n.content FROM InternalNote n", String.class).getSingleResult())
                .contains("Notes de l'autre fiche : Paie en espèces");
    }

    @Test
    @DisplayName("Deux fiches qui ont chacune des factures émises ne sont pas réunies")
    void twoInvoicedRecordsAreNotMerged() {
        em.merge(JpaTestFixtures.invoice(garage, booker, "FAC-1"));
        em.merge(JpaTestFixtures.invoice(garage, imported, "FAC-2"));
        em.flush();

        assertThat(service.find(garage.getId(), appointment.getId()).orElseThrow().mergeable()).isFalse();
        assertThatThrownBy(() -> service.merge(garage.getId(), appointment.getId(), imported.getId(), null))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("« La voiture est à lui maintenant » : elle change de fiche, le passé reste à l'ancien propriétaire")
    void theCarChangedHands() {
        Quote oldQuote = em.merge(JpaTestFixtures.quote(garage, imported, car, "DEV-1"));
        em.flush();

        service.transferVehicle(garage.getId(), appointment.getId(), imported.getId());

        assertThat(em.find(Vehicle.class, car.getId()).getClient().getId()).isEqualTo(booker.getId());
        assertThat(em.find(Quote.class, oldQuote.getId()).getClient().getId()).isEqualTo(imported.getId());
        assertThat(em.find(Appointment.class, appointment.getId()).getDeclaredVehicle()).isNull();
        assertThat(service.find(garage.getId(), appointment.getId())).isEmpty();
    }

    @Test
    @DisplayName("Même téléphone sur une autre fiche : proposé aussi, mais seulement pour une réservation en ligne")
    void samePhone() {
        em.find(Appointment.class, appointment.getId()).setVehicle(null);
        em.find(Client.class, imported.getId()).setPhone("+33 6 12 34 56 78");
        em.flush();

        BookingMatchResponse match = service.find(garage.getId(), appointment.getId()).orElseThrow();
        assertThat(match.reason()).isEqualTo("PHONE");
        assertThat(match.clientId()).isEqualTo(imported.getId());

        em.find(Appointment.class, appointment.getId()).setBookedOnline(false);
        em.flush();
        assertThat(service.find(garage.getId(), appointment.getId())).isEmpty();
    }

    @Test
    @DisplayName("Refusé si la fiche affichée n'est plus celle qui correspond")
    void theRecordShownMustStillBeTheRightOne() {
        assertThatThrownBy(() -> service.merge(garage.getId(), appointment.getId(), booker.getId(), null))
                .isInstanceOf(ConflictException.class);
    }

    private Client client(String firstName, String lastName, String email, String phone) {
        Client client = JpaTestFixtures.client(garage, firstName, lastName);
        client.setEmail(email);
        client.setPhone(phone);
        client.getGarages().add(garage);
        return em.merge(client);
    }
}
