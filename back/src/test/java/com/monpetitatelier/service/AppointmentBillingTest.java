package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Une visite ne se facture qu'une fois, et seulement une fois terminée. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentBillingTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @InjectMocks private InvoiceService invoiceService;

    private final UUID garageId = UUID.randomUUID();
    private final UUID clientId = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        Client client = Client.builder().firstName("Marie").build();
        client.setId(clientId);
        appointment = Appointment.builder().status(AppointmentStatus.COMPLETED).client(client).build();
        appointment.setId(id);
        when(appointmentRepository.findByIdAndGarageId(id, garageId)).thenReturn(Optional.of(appointment));
    }

    @Test
    void aFinishedAppointmentCanBeBilled() {
        assertThat(invoiceService.getBillableAppointment(id, garageId, clientId)).isSameAs(appointment);
    }

    @Test
    void anUnfinishedAppointmentOrAnotherClientIsRefused() {
        assertThatThrownBy(() -> invoiceService.getBillableAppointment(id, garageId, UUID.randomUUID()))
                .isInstanceOf(BadRequestException.class);
        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
        assertThatThrownBy(() -> invoiceService.getBillableAppointment(id, garageId, clientId))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void anActiveOrderIsBilledFromTheOrder() {
        RepairOrder order = RepairOrder.builder().orderNumber("OR-1").status(RepairOrderStatus.IN_PROGRESS).build();
        when(repairOrderRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(id, RepairOrderStatus.CANCELLED))
                .thenReturn(Optional.of(order));
        assertThatThrownBy(() -> invoiceService.getBillableAppointment(id, garageId, clientId))
                .isInstanceOf(ConflictException.class).hasMessageContaining("OR-1");
    }

    @Test
    void anAppointmentIsNeverBilledTwice() {
        when(invoiceRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(id, InvoiceStatus.CANCELLED))
                .thenReturn(Optional.of(Invoice.builder().invoiceNumber("FA-1").status(InvoiceStatus.ISSUED).build()));
        assertThatThrownBy(() -> invoiceService.getBillableAppointment(id, garageId, clientId))
                .isInstanceOf(ConflictException.class).hasMessageContaining("FA-1");
    }
}
