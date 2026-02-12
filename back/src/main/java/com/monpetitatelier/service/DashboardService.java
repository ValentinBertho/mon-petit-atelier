package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final AppointmentRepository appointmentRepository;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;

    public record DashboardStats(
            long todayAppointments,
            long weekAppointments,
            long totalClients,
            long totalVehicles,
            long pendingRepairOrders,
            long pendingQuotes,
            List<Appointment> upcomingAppointments
    ) {}

    public DashboardStats getDashboardStats(UUID garageId) {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.atTime(LocalTime.MAX);

        // Today's appointments
        List<Appointment> todayAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, todayEnd);
        long todayCount = todayAppointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .count();

        // Week's appointments (from today to 7 days, excluding cancelled)
        LocalDateTime weekEnd = today.plusDays(7).atStartOfDay();
        List<Appointment> weekAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd);
        long weekCount = weekAppointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .count();

        // Total clients (optimized with count query)
        long totalClients = clientRepository.countByGarageId(garageId);

        // Total vehicles (optimized with count query)
        long totalVehicles = vehicleRepository.countByGarageId(garageId);

        // Pending repair orders (optimized with count query)
        long pendingRepairOrders = repairOrderRepository.countByGarageIdAndStatus(garageId, RepairOrderStatus.PENDING);

        // Pending quotes (optimized with count query)
        long pendingQuotes = quoteRepository.countPendingByGarageId(garageId);

        // Upcoming appointments (today and future, non-cancelled, limited to 10)
        List<Appointment> upcomingAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd)
                .stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .sorted((a1, a2) -> a1.getStartTime().compareTo(a2.getStartTime()))
                .limit(10)
                .toList();

        return new DashboardStats(
                todayCount,
                weekCount,
                totalClients,
                totalVehicles,
                pendingRepairOrders,
                pendingQuotes,
                upcomingAppointments
        );
    }
}
