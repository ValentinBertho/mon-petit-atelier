package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.dto.response.DashboardResponse;
import com.monpetitatelier.dto.response.DayOverviewResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/dashboard")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class DashboardController {

    private final DashboardService dashboardService;
    private final com.monpetitatelier.service.AttentionService attentionService;
    private final AppointmentRepository appointmentRepository;
    private final RepairOrderRepository repairOrderRepository;

    @GetMapping
    public ResponseEntity<DashboardResponse> getDashboard(@PathVariable UUID garageId,
                                                          org.springframework.security.core.Authentication authentication) {
        // Le mécanicien voit l'activité (RDV, OR, devis en attente), pas les montants.
        boolean finance = GarageAccessValidator.canSeeFinance(authentication);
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
                .currentMonthRevenue(finance ? stats.currentMonthRevenue() : null)
                .previousMonthRevenue(finance ? stats.previousMonthRevenue() : null)
                .totalInvoiced(finance ? stats.totalInvoiced() : null)
                .totalCollected(finance ? stats.totalCollected() : null)
                .overdueAmount(finance ? stats.overdueAmount() : null)
                .repairOrderRevenue(finance ? stats.repairOrderRevenue() : null)
                .quoteRevenue(finance ? stats.quoteRevenue() : null)
                .miscRevenue(finance ? stats.miscRevenue() : null)
                .build();

        return ResponseEntity.ok(response);
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @GetMapping("/cash-closing")
    public ResponseEntity<com.monpetitatelier.dto.response.CashClosingResponse> getCashClosing(
            @PathVariable UUID garageId,
            @RequestParam(required = false) String date) {
        LocalDate day = date != null ? LocalDate.parse(date) : LocalDate.now();
        return ResponseEntity.ok(dashboardService.getCashClosing(garageId, day));
    }

    /** Ce qui mérite l'attention de l'atelier aujourd'hui. Le mécanicien n'y voit ni facturation ni montants. */
    @GetMapping("/attention")
    public ResponseEntity<List<com.monpetitatelier.dto.response.AttentionItemResponse>> getAttention(
            @PathVariable UUID garageId, org.springframework.security.core.Authentication authentication) {
        return ResponseEntity.ok(attentionService.getItems(garageId, GarageAccessValidator.canSeeFinance(authentication)));
    }

    @GetMapping("/day-overview")
    public ResponseEntity<DayOverviewResponse> getDayOverview(@PathVariable UUID garageId,
                                                               @RequestParam(required = false) String date) {
        LocalDate day = date != null ? LocalDate.parse(date) : LocalDate.now();
        LocalDateTime start = day.atStartOfDay();
        LocalDateTime end = day.atTime(23, 59, 59);

        List<Appointment> appointments = appointmentRepository.findByGarageIdAndStartTimeBetween(garageId, start, end);

        List<RepairOrder> orders = repairOrderRepository.findByGarageId(garageId);
        List<RepairOrder> activeOrders = orders.stream()
                .filter(ro -> ro.getStatus() == RepairOrderStatus.DRAFT
                        || ro.getStatus() == RepairOrderStatus.IN_PROGRESS
                        || ro.getStatus() == RepairOrderStatus.WAITING_PARTS)
                .collect(Collectors.toList());

        // Travaux terminés depuis moins de 7 jours et pas encore facturés : véhicule à rendre.
        LocalDateTime readySince = day.minusDays(7).atStartOfDay();
        List<RepairOrder> readyOrders = orders.stream()
                .filter(ro -> ro.getStatus() == RepairOrderStatus.COMPLETED)
                .filter(ro -> ro.getUpdatedAt() == null || !ro.getUpdatedAt().isBefore(readySince))
                .collect(Collectors.toList());

        DayOverviewResponse response = DayOverviewResponse.builder()
                .appointments(appointments.stream().map(this::mapToAppointmentResponse).collect(Collectors.toList()))
                .activeRepairOrders(activeOrders.stream().map(this::toSummary).collect(Collectors.toList()))
                .readyRepairOrders(readyOrders.stream().map(this::toSummary).collect(Collectors.toList()))
                .build();

        return ResponseEntity.ok(response);
    }

    private DayOverviewResponse.RepairOrderSummary toSummary(RepairOrder ro) {
        return DayOverviewResponse.RepairOrderSummary.builder()
                .id(ro.getId().toString())
                .orderNumber(ro.getOrderNumber())
                .status(ro.getStatus().name())
                .description(ro.getDescription())
                .clientFullName(ro.getClient() != null
                        ? ro.getClient().getFirstName() + " " + ro.getClient().getLastName() : null)
                .vehicleInfo(ro.getVehicle() != null ? ro.getVehicle().getDisplayLabel() : null)
                .mechanicFullName(ro.getMechanic() != null
                        ? ro.getMechanic().getFirstName() + " " + ro.getMechanic().getLastName() : null)
                .mechanicId(ro.getMechanic() != null ? ro.getMechanic().getId().toString() : null)
                .createdAt(ro.getCreatedAt())
                .build();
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
                .vehicleId(appointment.getVehicle() != null ? appointment.getVehicle().getId() : null)
                .vehicleInfo(appointment.getVehicle() != null
                        ? appointment.getVehicle().getDisplayLabel()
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
