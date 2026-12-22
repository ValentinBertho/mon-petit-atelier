package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Travail terminé ou signé que rien ne rattache à une facturation, en base. */
@JpaSliceTest
class UnbilledWorkQueryTest {

    private static final LocalDateTime NOW = LocalDateTime.now();

    @Autowired private EntityManager em;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private QuoteRepository quoteRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private RepairOrderRepository repairOrderRepository;

    private Garage garage;
    private Client client;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        client = em.merge(JpaTestFixtures.client(garage, "Marie", "Durand"));
        vehicle = em.merge(JpaTestFixtures.vehicle(garage, client, "AA-123-BB"));
    }

    private Appointment appointment(AppointmentStatus status, LocalDateTime start) {
        Appointment appointment = Appointment.builder().garage(garage).client(client).vehicle(vehicle)
                .status(status).startTime(start).endTime(start.plusHours(1)).build();
        em.persist(appointment);
        return appointment;
    }

    private Invoice invoice(InvoiceStatus status, String number) {
        Invoice invoice = JpaTestFixtures.invoice(garage, client, number);
        invoice.setStatus(status);
        return invoice;
    }

    private java.util.List<Appointment> unbilled() {
        em.flush();
        return appointmentRepository.findCompletedNotBilled(garage.getId(), NOW.minusDays(30));
    }

    @Test
    void onlyARecentFinishedAppointmentIsReported() {
        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        appointment(AppointmentStatus.CONFIRMED, NOW.minusDays(2));
        appointment(AppointmentStatus.NO_SHOW, NOW.minusDays(2));
        appointment(AppointmentStatus.COMPLETED, NOW.minusDays(40));
        Appointment free = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(3));
        free.setBillingWaivedAt(NOW);

        assertThat(unbilled()).containsExactly(done);
    }

    @Test
    void anActiveOrderHidesItButACancelledOneDoesNot() {
        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        RepairOrder order = JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-1");
        order.setAppointment(done);
        em.persist(order);
        assertThat(unbilled()).isEmpty();

        order.setStatus(RepairOrderStatus.CANCELLED);
        assertThat(unbilled()).containsExactly(done);
    }

    @Test
    void onlyAnIssuedInvoiceCountsAsBilled() {
        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        Invoice invoice = invoice(InvoiceStatus.DRAFT, null);
        invoice.setAppointment(done);
        em.persist(invoice);
        assertThat(unbilled()).containsExactly(done);

        invoice.setStatus(InvoiceStatus.ISSUED);
        assertThat(unbilled()).isEmpty();
    }

    @Test
    void anInvoiceMadeFromItsQuoteCountsAsBilled() {
        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        Quote quote = JpaTestFixtures.quote(garage, client, vehicle, "DEV-1");
        quote.setAppointment(done);
        em.persist(quote);
        assertThat(unbilled()).containsExactly(done);

        Invoice invoice = invoice(InvoiceStatus.PAID, "FA-1");
        invoice.setQuote(quote);
        em.persist(invoice);
        assertThat(unbilled()).isEmpty();
    }

    @Test
    void aDocumentEnteredApartIsFoundOnlyInItsPeriodAndWhenUnattached() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED, "FA-2");
        em.persist(invoice);
        RepairOrder order = JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-2");
        em.persist(order);
        em.flush();

        LocalDateTime from = NOW.minusDays(1);
        LocalDateTime to = NOW.plusDays(1);
        assertThat(invoiceRepository.existsUnattachedForClient(garage.getId(), client.getId(), from, to)).isTrue();
        assertThat(repairOrderRepository.existsUnattachedForClient(garage.getId(), client.getId(), from, to)).isTrue();
        assertThat(invoiceRepository.existsUnattachedForClient(garage.getId(), client.getId(), to, to.plusDays(7))).isFalse();

        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        invoice.setAppointment(done);
        order.setAppointment(done);
        em.flush();
        assertThat(invoiceRepository.existsUnattachedForClient(garage.getId(), client.getId(), from, to)).isFalse();
        assertThat(repairOrderRepository.existsUnattachedForClient(garage.getId(), client.getId(), from, to)).isFalse();
    }

    @Test
    void aSignedQuoteIsReportedUntilAnOrderOrAnInvoiceComesOutOfIt() {
        Quote signed = JpaTestFixtures.quote(garage, client, vehicle, "DEV-2");
        signed.setStatus(QuoteStatus.ACCEPTED);
        signed.setSignedAt(NOW.minusDays(1));
        em.persist(signed);
        em.flush();
        assertThat(quoteRepository.findAcceptedWithoutFollowUp(garage.getId(), NOW.minusDays(60))).containsExactly(signed);

        Invoice invoice = invoice(InvoiceStatus.DRAFT, null);
        invoice.setQuote(signed);
        em.persist(invoice);
        em.flush();
        assertThat(quoteRepository.findAcceptedWithoutFollowUp(garage.getId(), NOW.minusDays(60))).isEmpty();

        invoice.setStatus(InvoiceStatus.CANCELLED);
        RepairOrder order = JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-3");
        em.persist(order);
        signed.setRepairOrder(order);
        em.flush();
        assertThat(quoteRepository.findAcceptedWithoutFollowUp(garage.getId(), NOW.minusDays(60))).isEmpty();
    }

    @Test
    void anUpcomingOrStartedAppointmentMeansTheWorkIsPlanned() {
        appointment(AppointmentStatus.CONFIRMED, NOW.minusDays(2));
        em.flush();
        assertThat(appointmentRepository.hasPlannedWork(garage.getId(), client.getId(), NOW)).isFalse();

        appointment(AppointmentStatus.CONFIRMED, NOW.plusDays(2));
        em.flush();
        assertThat(appointmentRepository.hasPlannedWork(garage.getId(), client.getId(), NOW)).isTrue();
    }

    @Test
    void aRevisedQuoteOrASecondOrderDoesNotBreakTheAppointment() {
        Appointment done = appointment(AppointmentStatus.COMPLETED, NOW.minusDays(2));
        for (String number : new String[] {"DEV-3", "DEV-4"}) {
            Quote quote = JpaTestFixtures.quote(garage, client, vehicle, number);
            quote.setAppointment(done);
            em.persist(quote);
        }
        RepairOrder active = JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-4");
        active.setAppointment(done);
        em.persist(active);
        RepairOrder cancelled = JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-5");
        cancelled.setAppointment(done);
        cancelled.setStatus(RepairOrderStatus.CANCELLED);
        em.persist(cancelled);
        em.flush();

        assertThat(quoteRepository.findFirstByAppointmentIdOrderByCreatedAtDesc(done.getId())).isPresent();
        assertThat(repairOrderRepository.findForAppointment(done.getId())).contains(active);
    }
}
