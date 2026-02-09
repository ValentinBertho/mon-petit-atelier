package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AppointmentRequest;
import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.dto.response.TimeSlotResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.service.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping
    public ResponseEntity<List<AppointmentResponse>> listByDate(@PathVariable UUID garageId,
                                                                @RequestParam LocalDate date) {
        List<Appointment> appointments = appointmentService.getAppointmentsByDate(garageId, date);
        List<AppointmentResponse> responses = appointments.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/week")
    public ResponseEntity<List<AppointmentResponse>> listByWeek(@PathVariable UUID garageId,
                                                                @RequestParam LocalDate weekStart) {
        List<Appointment> appointments = appointmentService.getAppointmentsByWeek(garageId, weekStart);
        List<AppointmentResponse> responses = appointments.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/slots")
    public ResponseEntity<List<TimeSlotResponse>> getAvailableSlots(@PathVariable UUID garageId,
                                                                    @RequestParam LocalDate date,
                                                                    @RequestParam UUID serviceId) {
        List<TimeSlotResponse> slots = appointmentService.getAvailableSlots(garageId, date, serviceId);
        return ResponseEntity.ok(slots);
    }

    @PostMapping
    public ResponseEntity<AppointmentResponse> createAppointment(@PathVariable UUID garageId,
                                                                 @Valid @RequestBody AppointmentRequest request) {
        Appointment appointment = Appointment.builder()
                .startTime(request.getStartTime())
                .status(AppointmentStatus.PENDING)
                .clientNotes(request.getClientNotes())
                .build();

        Appointment saved = appointmentService.createAppointment(garageId, appointment,
                request.getServiceId(), request.getVehicleId(), request.getMechanicId());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<AppointmentResponse> confirmAppointment(@PathVariable UUID garageId,
                                                                  @PathVariable UUID id) {
        Appointment appointment = appointmentService.updateStatus(garageId, id, AppointmentStatus.CONFIRMED);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/start")
    public ResponseEntity<AppointmentResponse> startAppointment(@PathVariable UUID garageId,
                                                                @PathVariable UUID id) {
        Appointment appointment = appointmentService.updateStatus(garageId, id, AppointmentStatus.IN_PROGRESS);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<AppointmentResponse> completeAppointment(@PathVariable UUID garageId,
                                                                   @PathVariable UUID id) {
        Appointment appointment = appointmentService.updateStatus(garageId, id, AppointmentStatus.COMPLETED);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AppointmentResponse> cancelAppointment(@PathVariable UUID garageId,
                                                                 @PathVariable UUID id) {
        Appointment appointment = appointmentService.updateStatus(garageId, id, AppointmentStatus.CANCELLED);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    private AppointmentResponse mapToResponse(Appointment appointment) {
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
}
