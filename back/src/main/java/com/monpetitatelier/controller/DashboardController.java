package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.dto.response.DashboardResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final AppointmentService appointmentService;

    @GetMapping
    public ResponseEntity<DashboardResponse> getDashboard(@PathVariable UUID garageId) {
        DashboardResponse stats = dashboardService.getDashboardStats(garageId);

        List<Appointment> upcoming = appointmentService.getUpcomingAppointments(garageId);
        List<AppointmentResponse> upcomingResponses = upcoming.stream()
                .map(this::mapToAppointmentResponse)
                .collect(Collectors.toList());

        stats.setUpcomingAppointments(upcomingResponses);

        return ResponseEntity.ok(stats);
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
}
