package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.CounterIntakeRequest;
import com.monpetitatelier.dto.request.CounterIntakeRequest.Target;
import com.monpetitatelier.dto.response.ClientMatchResponse;
import com.monpetitatelier.dto.response.CounterIntakeResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.RepairOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Accueil au comptoir : client, véhicule et devis ou ordre de réparation, en une seule transaction.
 * Un refus n'enregistre rien, donc recommencer ne crée pas un second client.
 */
@Service
@RequiredArgsConstructor
public class CounterIntakeService {

    private final ClientService clientService;
    private final ClientLookupService clientLookupService;
    private final VehicleService vehicleService;
    private final GarageManagementService garageManagementService;
    private final AppointmentService appointmentService;
    private final RepairOrderService repairOrderService;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteService quoteService;
    private final AppointmentPriceService appointmentPriceService;

    @Transactional
    public CounterIntakeResponse open(UUID garageId, CounterIntakeRequest request) {
        Client client = resolveClient(garageId, request);
        Appointment appointment = resolveAppointment(garageId, request, client);
        Vehicle vehicle = resolveVehicle(garageId, request, client, appointment);
        String demand = blankToNull(request.getDemand());

        if (request.getTarget() == Target.QUOTE) {
            Quote draft = Quote.builder()
                    .client(client)
                    .vehicle(vehicle)
                    .appointment(appointment)
                    .clientRequestMessage(demand)
                    .validUntil(LocalDate.now().plusDays(30))
                    .build();
            appointmentPriceService.addServiceLine(draft, appointment);
            Quote quote = quoteService.createQuote(garageId, draft);
            return new CounterIntakeResponse("QUOTE", quote.getId(), false);
        }

        if (vehicle == null) {
            throw new BadRequestException("Indiquez le véhicule pour commencer la réparation.");
        }
        if (appointment != null) {
            Optional<RepairOrder> current = repairOrderRepository
                    .findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(appointment.getId(), RepairOrderStatus.CANCELLED);
            if (current.isPresent()) {
                return new CounterIntakeResponse("REPAIR_ORDER", current.get().getId(), true);
            }
        }
        RepairOrder order = appointmentPriceService.openRepairOrder(garageId, RepairOrder.builder()
                .client(client)
                .vehicle(vehicle)
                .appointment(appointment)
                .mechanic(appointment != null ? appointment.getMechanic() : null)
                .description(demand)
                .build(), appointment);
        // Le client est devant le comptoir : pas d'e-mail « travaux commencés ».
        repairOrderService.updateStatus(order.getId(), garageId, RepairOrderStatus.IN_PROGRESS, null);
        startAppointment(garageId, appointment, vehicle);
        return new CounterIntakeResponse("REPAIR_ORDER", order.getId(), false);
    }

    private Client resolveClient(UUID garageId, CounterIntakeRequest request) {
        if (request.getClientId() != null) {
            return clientService.getClientById(request.getClientId(), garageId);
        }
        String firstName = blankToNull(request.getFirstName());
        String lastName = blankToNull(request.getLastName());
        if (firstName == null || lastName == null) {
            throw new BadRequestException("Indiquez le prénom et le nom du client.");
        }
        String phone = blankToNull(request.getPhone());
        if (!request.isNewClientConfirmed()) {
            List<ClientMatchResponse> known = clientLookupService
                    .findKnown(garageId, firstName + " " + lastName, phone, null);
            if (!known.isEmpty()) {
                ClientMatchResponse match = known.get(0);
                throw new ConflictException(match.getFirstName() + " " + match.getLastName()
                        + " a déjà une fiche dans cet atelier.");
            }
        }
        return clientService.createClient(garageId, Client.builder()
                .firstName(firstName).lastName(lastName).phone(phone).build()).client();
    }

    private Vehicle resolveVehicle(UUID garageId, CounterIntakeRequest request, Client client, Appointment appointment) {
        if (request.getVehicleId() != null) {
            Vehicle vehicle = vehicleService.getVehicleById(request.getVehicleId(), garageId);
            // Voiture du rendez-vous pris en ligne : elle peut être sur la fiche d'un autre (conjoint, ancien propriétaire).
            boolean booked = appointment != null && appointment.getVehicle() != null
                    && appointment.getVehicle().getId().equals(vehicle.getId());
            if (!booked) ensureOwner(vehicle, client);
            return vehicle;
        }
        CounterIntakeRequest.NewVehicle input = request.getNewVehicle();
        if (input == null) return null;

        Vehicle vehicle = Vehicle.builder()
                .vehicleType(VehicleService.resolveVehicleType(
                        garageManagementService.getGarageById(garageId), input.getVehicleType()))
                .registrationNumber(blankToNull(input.getRegistrationNumber()))
                .brand(blankToNull(input.getBrand()))
                .model(blankToNull(input.getModel()))
                .build();
        VehicleService.validateIdentification(vehicle);
        Vehicle saved = vehicleService.createVehicle(garageId, vehicle, client.getId()).vehicle();
        ensureOwner(saved, client);
        return saved;
    }

    /** Une plaque déjà connue appartient peut-être à quelqu'un d'autre : on ne mélange pas les fiches. */
    private static void ensureOwner(Vehicle vehicle, Client client) {
        Client owner = vehicle.getClient();
        if (!owner.getId().equals(client.getId())) {
            throw new ConflictException(vehicle.getDisplayLabel() + " est dans la fiche de "
                    + owner.getFirstName() + " " + owner.getLastName()
                    + ". Si le véhicule a changé de propriétaire, archivez-le d'abord dans Véhicules.");
        }
    }

    private Appointment resolveAppointment(UUID garageId, CounterIntakeRequest request, Client client) {
        if (request.getAppointmentId() == null) return null;
        Appointment appointment = appointmentService.getAppointmentById(request.getAppointmentId(), garageId);
        if (appointment.getClient() == null || !appointment.getClient().getId().equals(client.getId())) {
            throw new BadRequestException("Ce rendez-vous est celui d'un autre client.");
        }
        return appointment;
    }

    /** Les travaux commencent : le rendez-vous n'a plus à être confirmé ni démarré à la main. */
    private void startAppointment(UUID garageId, Appointment appointment, Vehicle vehicle) {
        if (appointment == null) return;
        if (appointment.getVehicle() == null) {
            appointment.setVehicle(vehicle);
        }
        if (appointment.getStatus() == AppointmentStatus.PENDING) {
            appointmentService.confirmAppointment(appointment.getId(), garageId);
        }
        if (appointment.getStatus() == AppointmentStatus.CONFIRMED) {
            appointmentService.startAppointment(appointment.getId(), garageId);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
