package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AppointmentRequest;
import com.monpetitatelier.dto.response.*;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/public")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicController {

    private final GarageManagementService garageManagementService;
    private final AppointmentService appointmentService;
    private final ClientService clientService;
    private final VehicleService vehicleService;

    @GetMapping("/garages/{slug}")
    public ResponseEntity<GaragePublicResponse> getGaragePublicPage(@PathVariable String slug) {
        Garage garage = garageManagementService.getGarageBySlug(slug);

        List<GarageServiceResponse> services = garage.getServices().stream()
                .filter(GarageService::isActive)
                .map(this::mapToServiceResponse)
                .collect(Collectors.toList());

        List<AvailabilityResponse> availabilities = garage.getAvailabilities().stream()
                .filter(Availability::isActive)
                .map(this::mapToAvailabilityResponse)
                .collect(Collectors.toList());

        GaragePublicResponse response = GaragePublicResponse.builder()
                .name(garage.getName())
                .slug(garage.getSlug())
                .addressLine1(garage.getAddressLine1())
                .zipCode(garage.getZipCode())
                .city(garage.getCity())
                .phone(garage.getPhone())
                .email(garage.getEmail())
                .description(garage.getDescription())
                .logoUrl(garage.getLogoUrl())
                .services(services)
                .availabilities(availabilities)
                .build();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/garages/{slug}/slots")
    public ResponseEntity<List<TimeSlotResponse>> getAvailableSlots(@PathVariable String slug,
                                                                    @RequestParam LocalDate date,
                                                                    @RequestParam UUID serviceId) {
        Garage garage = garageManagementService.getGarageBySlug(slug);
        List<TimeSlotResponse> slots = appointmentService.getAvailableSlots(garage.getId(), date, serviceId)
                .stream()
                .map(ts -> TimeSlotResponse.builder()
                        .startTime(ts.startTime())
                        .endTime(ts.endTime())
                        .available(true)
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(slots);
    }

    @PostMapping("/garages/{slug}/appointments")
    @Transactional
    public ResponseEntity<AppointmentResponse> bookAppointment(@PathVariable String slug,
                                                               @Valid @RequestBody AppointmentRequest request) {
        Garage garage = garageManagementService.getGarageBySlug(slug);

        // Find or create client (multi-garage support)
        Client client;
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            // Try to find existing client by email
            java.util.Optional<Client> existingClient = clientService.findByEmail(request.getEmail());
            if (existingClient.isPresent()) {
                // Client exists, ensure garage is associated
                client = clientService.associateGarageToClient(existingClient.get().getId(), garage.getId());
            } else {
                // Create new client
                Client newClient = Client.builder()
                        .firstName(request.getFirstName())
                        .lastName(request.getLastName())
                        .email(request.getEmail())
                        .phone(request.getPhone())
                        .build();
                client = clientService.createClient(garage.getId(), newClient);
            }
        } else {
            // No email, create new client
            Client newClient = Client.builder()
                    .firstName(request.getFirstName())
                    .lastName(request.getLastName())
                    .email(request.getEmail())
                    .phone(request.getPhone())
                    .build();
            client = clientService.createClient(garage.getId(), newClient);
        }

        // Find or create vehicle
        Vehicle vehicle = null;
        if (request.getRegistrationNumber() != null && !request.getRegistrationNumber().isBlank()) {
            vehicle = vehicleService.findByRegistrationNumberAndGarageId(
                    request.getRegistrationNumber(), garage.getId())
                    .orElseGet(() -> {
                        Vehicle newVehicle = Vehicle.builder()
                                .registrationNumber(request.getRegistrationNumber())
                                .brand(request.getVehicleBrand())
                                .model(request.getVehicleModel())
                                .client(client)
                                .garage(garage)
                                .build();
                        return vehicleService.createVehicle(garage.getId(), newVehicle);
                    });
        }

        // Get service to compute endTime
        GarageService garageService = garageManagementService.getServiceById(request.getServiceId());

        Appointment appointment = Appointment.builder()
                .startTime(request.getStartTime())
                .endTime(request.getStartTime().plusMinutes(garageService.getDurationMinutes()))
                .status(AppointmentStatus.PENDING)
                .clientNotes(request.getClientNotes())
                .garage(garage)
                .client(client)
                .vehicle(vehicle)
                .service(garageService)
                .build();

        Appointment saved = appointmentService.createAppointment(garage.getId(), appointment);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToAppointmentResponse(saved));
    }

    private AppointmentResponse mapToAppointmentResponse(Appointment appointment) {
        return AppointmentResponse.builder()
                .id(appointment.getId())
                .startTime(appointment.getStartTime())
                .endTime(appointment.getEndTime())
                .status(appointment.getStatus().name())
                .notes(appointment.getNotes())
                .clientNotes(appointment.getClientNotes())
                .clientFullName(appointment.getClient() != null
                        ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                        : null)
                .clientPhone(appointment.getClient() != null
                        ? appointment.getClient().getPhone()
                        : null)
                .vehicleInfo(appointment.getVehicle() != null
                        ? appointment.getVehicle().getBrand() + " " + appointment.getVehicle().getModel()
                                + " - " + appointment.getVehicle().getRegistrationNumber()
                        : null)
                .serviceName(appointment.getService() != null
                        ? appointment.getService().getName()
                        : null)
                .serviceDuration(appointment.getService() != null
                        ? appointment.getService().getDurationMinutes()
                        : null)
                .mechanicFullName(appointment.getMechanic() != null
                        ? appointment.getMechanic().getFirstName() + " " + appointment.getMechanic().getLastName()
                        : null)
                .createdAt(appointment.getCreatedAt())
                .build();
    }

    private GarageServiceResponse mapToServiceResponse(GarageService service) {
        return GarageServiceResponse.builder()
                .id(service.getId())
                .name(service.getName())
                .description(service.getDescription())
                .durationMinutes(service.getDurationMinutes())
                .estimatedPrice(service.getEstimatedPrice())
                .active(service.isActive())
                .build();
    }

    private AvailabilityResponse mapToAvailabilityResponse(Availability availability) {
        return AvailabilityResponse.builder()
                .id(availability.getId())
                .dayOfWeek(availability.getDayOfWeek().name())
                .startTime(availability.getStartTime())
                .endTime(availability.getEndTime())
                .slotDurationMinutes(availability.getSlotDurationMinutes())
                .active(availability.isActive())
                .build();
    }
}
