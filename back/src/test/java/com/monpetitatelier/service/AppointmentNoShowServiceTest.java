package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

/**
 * Statut « non présenté ».
 *
 * <p>Confondre un lapin avec une annulation empêchait de mesurer le phénomène et d'identifier un
 * client récidiviste. Le marquage n'est possible qu'après l'heure du rendez-vous : avant, le client
 * peut encore arriver.
 */
@ExtendWith(MockitoExtension.class)
class AppointmentNoShowServiceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private AvailabilityRepository availabilityRepository;
    @Mock private ClosureDayRepository closureDayRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private GarageServiceRepository garageServiceRepository;
    @Mock private SlotReservationRepository slotReservationRepository;

    @InjectMocks private AppointmentService appointmentService;

    private UUID garageId;
    private UUID appointmentId;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        garageId = UUID.randomUUID();
        appointmentId = UUID.randomUUID();

        appointment = new Appointment();
        appointment.setId(appointmentId);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setStartTime(LocalDateTime.now().minusHours(2));

        lenient().when(appointmentRepository.findByIdAndGarageId(appointmentId, garageId))
                .thenReturn(Optional.of(appointment));
        lenient().when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Un rendez-vous confirmé et passé peut être marqué non présenté")
    void confirmedPastAppointmentCanBeMarkedNoShow() {
        Appointment result = appointmentService.markNoShow(appointmentId, garageId);
        assertThat(result.getStatus()).isEqualTo(AppointmentStatus.NO_SHOW);
    }

    @Test
    @DisplayName("Un rendez-vous à venir ne peut pas être marqué non présenté")
    void futureAppointmentCannotBeMarkedNoShow() {
        appointment.setStartTime(LocalDateTime.now().plusHours(3));

        assertThatThrownBy(() -> appointmentService.markNoShow(appointmentId, garageId))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("pas encore commencé");
    }

    @Test
    @DisplayName("Un rendez-vous honoré ne peut pas devenir un lapin")
    void completedAppointmentCannotBecomeNoShow() {
        appointment.setStatus(AppointmentStatus.COMPLETED);

        assertThatThrownBy(() -> appointmentService.markNoShow(appointmentId, garageId))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Un rendez-vous déjà annulé ne peut pas devenir un lapin")
    void cancelledAppointmentCannotBecomeNoShow() {
        appointment.setStatus(AppointmentStatus.CANCELLED);

        assertThatThrownBy(() -> appointmentService.markNoShow(appointmentId, garageId))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Le lapin reste distinct de l'annulation")
    void noShowIsDistinctFromCancellation() {
        appointmentService.markNoShow(appointmentId, garageId);
        assertThat(appointment.getStatus()).isNotEqualTo(AppointmentStatus.CANCELLED);
    }
}
