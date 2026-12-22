package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AppointmentRequest;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.BookingRetryService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.NotificationTriggerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le mécanicien choisi sur « Nouveau rendez-vous » est enregistré, et seulement s'il est de l'atelier. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentMechanicTest {

    @Mock GarageManagementService garageManagementService;
    @Mock BookingRetryService bookingRetryService;
    @Mock UserRepository userRepository;
    @Mock NotificationTriggerService notificationTriggerService;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) com.monpetitatelier.repository.AppointmentMessageRepository appointmentMessageRepository;
    @Mock com.monpetitatelier.repository.RepairOrderRepository repairOrderRepository;
    @Mock com.monpetitatelier.repository.QuoteRepository quoteRepository;
    @Mock com.monpetitatelier.repository.InvoiceRepository invoiceRepository;
    @InjectMocks AppointmentController controller;

    private final UUID garageId = UUID.randomUUID();
    private final UUID serviceId = UUID.randomUUID();
    private final UUID mechanicId = UUID.randomUUID();
    private final Garage garage = Garage.builder().name("Garage").build();
    private Appointment created;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        garage.setId(garageId);
        GarageService service = GarageService.builder().name("Révision").durationMinutes(60).build();
        service.setId(serviceId);
        when(garageManagementService.getServiceById(serviceId, garageId)).thenReturn(service);
        when(garageManagementService.getGarageById(garageId)).thenReturn(garage);
        when(bookingRetryService.createWithRetry(eq(garageId), any())).thenAnswer(call -> {
            created = ((Supplier<Appointment>) call.getArgument(1)).get();
            created.setId(UUID.randomUUID());
            return created;
        });
    }

    private AppointmentRequest request() {
        AppointmentRequest request = new AppointmentRequest();
        request.setServiceId(serviceId);
        request.setMechanicId(mechanicId);
        request.setStartTime(LocalDateTime.now().plusDays(1));
        return request;
    }

    private User mechanicOf(Garage employer) {
        User mechanic = User.builder().firstName("Nadia").lastName("Roussel").garage(employer).build();
        mechanic.setId(mechanicId);
        return mechanic;
    }

    @Test
    void theChosenMechanicIsSaved() {
        when(userRepository.findById(mechanicId)).thenReturn(Optional.of(mechanicOf(garage)));

        controller.createAppointment(garageId, request());

        assertThat(created.getMechanic().getId()).isEqualTo(mechanicId);
    }

    @Test
    void aMechanicFromAnotherGarageIsRefused() {
        Garage other = Garage.builder().build();
        other.setId(UUID.randomUUID());
        when(userRepository.findById(mechanicId)).thenReturn(Optional.of(mechanicOf(other)));

        assertThatThrownBy(() -> controller.createAppointment(garageId, request()))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(bookingRetryService, never()).createWithRetry(any(), any());
    }
}
