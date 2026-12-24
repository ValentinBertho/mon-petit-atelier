package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.CounterIntakeRequest;
import com.monpetitatelier.dto.request.CounterIntakeRequest.Target;
import com.monpetitatelier.dto.response.ClientMatchResponse;
import com.monpetitatelier.dto.response.CounterIntakeResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.RepairOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CounterIntakeServiceTest {

    @Mock private ClientService clientService;
    @Mock private ClientLookupService clientLookupService;
    @Mock private VehicleService vehicleService;
    @Mock private GarageManagementService garageManagementService;
    @Mock private AppointmentService appointmentService;
    @Mock private RepairOrderService repairOrderService;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private QuoteService quoteService;
    @Mock private AppointmentPriceService appointmentPriceService;

    @InjectMocks private CounterIntakeService service;

    private final UUID garageId = UUID.randomUUID();
    private final Client julie = client("Julie", "Robin");
    private final Vehicle car = vehicle(julie);

    @BeforeEach
    void setUp() {
        lenient().when(garageManagementService.getGarageById(garageId)).thenReturn(new Garage());
        lenient().when(clientService.getClientById(julie.getId(), garageId)).thenReturn(julie);
        lenient().when(vehicleService.getVehicleById(car.getId(), garageId)).thenReturn(car);
        lenient().when(appointmentPriceService.openRepairOrder(eq(garageId), any(), any())).thenAnswer(inv -> {
            RepairOrder order = inv.getArgument(1);
            order.setId(UUID.randomUUID());
            return order;
        });
        lenient().when(quoteService.createQuote(eq(garageId), any())).thenAnswer(inv -> inv.getArgument(1));
    }

    @Test
    void aNewClientStartsARepairInOneGo() {
        when(clientLookupService.findKnown(garageId, "Julie Robin", "0612345678", null)).thenReturn(List.of());
        when(clientService.createClient(eq(garageId), any()))
                .thenReturn(new ClientService.ClientCreationResult(julie, false));
        when(vehicleService.createVehicle(eq(garageId), any(), eq(julie.getId())))
                .thenReturn(new VehicleService.VehicleCreationResult(car, false));
        CounterIntakeRequest request = newClient(Target.REPAIR_ORDER);
        request.setNewVehicle(plate("AB-123-CD"));
        request.setDemand(" Bruit au freinage ");

        CounterIntakeResponse response = service.open(garageId, request);

        ArgumentCaptor<RepairOrder> order = ArgumentCaptor.forClass(RepairOrder.class);
        verify(appointmentPriceService).openRepairOrder(eq(garageId), order.capture(), any());
        assertThat(order.getValue().getDescription()).isEqualTo("Bruit au freinage");
        assertThat(order.getValue().getVehicle()).isSameAs(car);
        verify(repairOrderService).updateStatus(response.documentId(), garageId, RepairOrderStatus.IN_PROGRESS, null);
    }

    @Test
    void aKnownClientIsNotCreatedTwiceUnlessTheWorkshopSaysSo() {
        lenient().when(clientLookupService.findKnown(any(), any(), any(), any())).thenReturn(List.of(
                ClientMatchResponse.builder().firstName("Julie").lastName("Robin").build()));
        CounterIntakeRequest request = newClient(Target.QUOTE);
        assertThatThrownBy(() -> service.open(garageId, request)).isInstanceOf(ConflictException.class);
        verify(clientService, never()).createClient(any(), any());

        when(clientService.createClient(eq(garageId), any()))
                .thenReturn(new ClientService.ClientCreationResult(julie, false));
        request.setNewClientConfirmed(true);
        assertThat(service.open(garageId, request).documentType()).isEqualTo("QUOTE");
    }

    @Test
    void thePlateOfAnotherClientIsRefused() {
        Vehicle elsewhere = vehicle(client("Marc", "Petit"));
        when(vehicleService.createVehicle(eq(garageId), any(), eq(julie.getId())))
                .thenReturn(new VehicleService.VehicleCreationResult(elsewhere, true));
        CounterIntakeRequest request = knownClient(Target.REPAIR_ORDER);
        request.setNewVehicle(plate("AB-123-CD"));

        assertThatThrownBy(() -> service.open(garageId, request))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Marc Petit");
        verify(repairOrderService, never()).createRepairOrder(any(), any());
    }

    @Test
    void theRequestOnAQuoteIsKeptAndTheVehicleIsOptional() {
        CounterIntakeRequest request = knownClient(Target.QUOTE);
        request.setDemand("Embrayage");
        service.open(garageId, request);

        ArgumentCaptor<Quote> quote = ArgumentCaptor.forClass(Quote.class);
        verify(quoteService).createQuote(eq(garageId), quote.capture());
        assertThat(quote.getValue().getClientRequestMessage()).isEqualTo("Embrayage");
        assertThat(quote.getValue().getNotes()).isNull();

        CounterIntakeRequest repair = knownClient(Target.REPAIR_ORDER);
        assertThatThrownBy(() -> service.open(garageId, repair)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void theAppointmentOfTheDayIsStartedAndNeverOpenedTwice() {
        Appointment appointment = new Appointment();
        appointment.setId(UUID.randomUUID());
        appointment.setClient(julie);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        when(appointmentService.getAppointmentById(appointment.getId(), garageId)).thenReturn(appointment);
        CounterIntakeRequest request = knownClient(Target.REPAIR_ORDER);
        request.setVehicleId(car.getId());
        request.setAppointmentId(appointment.getId());

        assertThat(service.open(garageId, request).alreadyOpen()).isFalse();
        verify(appointmentService).startAppointment(appointment.getId(), garageId);

        RepairOrder existing = new RepairOrder();
        existing.setId(UUID.randomUUID());
        when(repairOrderRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(
                appointment.getId(), RepairOrderStatus.CANCELLED)).thenReturn(Optional.of(existing));
        CounterIntakeResponse again = service.open(garageId, request);
        assertThat(again.alreadyOpen()).isTrue();
        assertThat(again.documentId()).isEqualTo(existing.getId());
    }

    /** Voiture réservée en ligne par quelqu'un d'autre que son propriétaire (conjoint, voiture rachetée). */
    @Test
    void theCarOfTheAppointmentIsAcceptedEvenOnAnotherRecord() {
        Vehicle marcsCar = vehicle(client("Marc", "Petit"));
        when(vehicleService.getVehicleById(marcsCar.getId(), garageId)).thenReturn(marcsCar);
        CounterIntakeRequest request = knownClient(Target.REPAIR_ORDER);
        request.setVehicleId(marcsCar.getId());
        assertThatThrownBy(() -> service.open(garageId, request)).isInstanceOf(ConflictException.class);

        Appointment appointment = new Appointment();
        appointment.setId(UUID.randomUUID());
        appointment.setClient(julie);
        appointment.setVehicle(marcsCar);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        when(appointmentService.getAppointmentById(appointment.getId(), garageId)).thenReturn(appointment);
        request.setAppointmentId(appointment.getId());
        assertThat(service.open(garageId, request).documentType()).isEqualTo("REPAIR_ORDER");
    }

    private static Client client(String firstName, String lastName) {
        Client client = Client.builder().firstName(firstName).lastName(lastName).build();
        client.setId(UUID.randomUUID());
        return client;
    }

    private static Vehicle vehicle(Client owner) {
        Vehicle vehicle = Vehicle.builder().client(owner).brand("Peugeot").registrationNumber("AB-123-CD").build();
        vehicle.setId(UUID.randomUUID());
        return vehicle;
    }

    private static CounterIntakeRequest newClient(Target target) {
        CounterIntakeRequest request = new CounterIntakeRequest();
        request.setTarget(target);
        request.setFirstName("Julie");
        request.setLastName("Robin");
        request.setPhone("0612345678");
        return request;
    }

    private CounterIntakeRequest knownClient(Target target) {
        CounterIntakeRequest request = new CounterIntakeRequest();
        request.setTarget(target);
        request.setClientId(julie.getId());
        return request;
    }

    private static CounterIntakeRequest.NewVehicle plate(String plate) {
        CounterIntakeRequest.NewVehicle vehicle = new CounterIntakeRequest.NewVehicle();
        vehicle.setRegistrationNumber(plate);
        return vehicle;
    }
}
