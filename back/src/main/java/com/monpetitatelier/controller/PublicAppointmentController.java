package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.PublicAppointmentRequest;
import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.service.PublicAppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/public/garages/{garageId}/appointments")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicAppointmentController {

    private final PublicAppointmentService publicAppointmentService;

    @PostMapping
    @Transactional
    public ResponseEntity<AppointmentResponse> createPublicAppointment(
            @PathVariable UUID garageId,
            @Valid @RequestBody PublicAppointmentRequest request) {

        Appointment appointment = publicAppointmentService.createPublicAppointment(garageId, request);

        AppointmentResponse response = AppointmentResponse.builder()
                .id(appointment.getId())
                .startTime(appointment.getStartTime())
                .endTime(appointment.getEndTime())
                .status(appointment.getStatus().name())
                .clientNotes(appointment.getClientNotes())
                .serviceName(appointment.getService() != null ? appointment.getService().getName() : null)
                .serviceId(appointment.getService() != null ? appointment.getService().getId() : null)
                .clientFullName(appointment.getClient() != null
                        ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                        : null)
                .vehicleInfo(appointment.getVehicle() != null
                        ? appointment.getVehicle().getBrand() + " " + appointment.getVehicle().getModel()
                                + " - " + appointment.getVehicle().getRegistrationNumber()
                        : null)
                .createdAt(appointment.getCreatedAt())
                .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
