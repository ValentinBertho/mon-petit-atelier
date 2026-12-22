package com.monpetitatelier.service;

import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.AvailabilityRepository;
import com.monpetitatelier.repository.ClosureDayRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import com.monpetitatelier.repository.SlotReservationRepository;
import com.monpetitatelier.util.WorkshopClock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Une heure déjà passée n'est pas proposée : la choisir était refusé après toute la saisie. */
@ExtendWith(MockitoExtension.class)
class PastSlotTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private AvailabilityRepository availabilityRepository;
    @Mock private ClosureDayRepository closureDayRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private GarageServiceRepository garageServiceRepository;
    @Mock private SlotReservationRepository slotReservationRepository;

    @InjectMocks private AppointmentService appointmentService;

    @Test
    void onlyHoursToComeAreOffered() {
        UUID garageId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        when(availabilityRepository.findByGarageIdAndDayOfWeekAndActiveTrue(any(), any())).thenReturn(List.of(
                Availability.builder().startTime(LocalTime.MIDNIGHT).endTime(LocalTime.of(23, 30))
                        .maxConcurrentAppointments(1).build()));
        when(garageServiceRepository.findById(serviceId))
                .thenReturn(Optional.of(GarageService.builder().durationMinutes(30).build()));
        lenient().when(appointmentRepository.countOverlapping(any(), any(), any())).thenReturn(0L);

        LocalDate today = WorkshopClock.now().toLocalDate();
        assertThat(appointmentService.getAvailableSlots(garageId, today, serviceId))
                .allMatch(slot -> slot.startTime().isAfter(WorkshopClock.now().minusMinutes(1)));
        assertThat(appointmentService.getAvailableSlots(garageId, today.minusDays(1), serviceId)).isEmpty();
        assertThat(appointmentService.getAvailableSlots(garageId, today.plusDays(1), serviceId)).hasSize(47);
    }
}
