package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.dto.response.DashboardResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/dashboard")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ResponseEntity<DashboardResponse> getDashboard(@PathVariable UUID garageId) {
        DashboardService.DashboardStats stats = dashboardService.getDashboardStats(garageId);

        List<AppointmentResponse> upcomingResponses = stats.upcomingAppointments().stream()
                .map(this::mapToAppointmentResponse)
                .collect(Collectors.toList());

        DashboardResponse response = DashboardResponse.builder()
                .todayAppointments(stats.todayAppointments())
                .weekAppointments(stats.weekAppointments())
                .totalClients(stats.totalClients())
                .totalVehicles(stats.totalVehicles())
                .pendingRepairOrders(stats.pendingRepairOrders())
                .pendingQuotes(stats.pendingQuotes())
                .upcomingAppointments(upcomingResponses)
                .currentMonthRevenue(stats.currentMonthRevenue())
                .previousMonthRevenue(stats.previousMonthRevenue())
                .totalInvoiced(stats.totalInvoiced())
                .totalCollected(stats.totalCollected())
                .overdueAmount(stats.overdueAmount())
                .repairOrderRevenue(stats.repairOrderRevenue())
                .quoteRevenue(stats.quoteRevenue())
                .miscRevenue(stats.miscRevenue())
                .build();

        return ResponseEntity.ok(response);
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
