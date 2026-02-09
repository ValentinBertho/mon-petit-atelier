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
        long todayCount = todayAppointments.size();

        // Week's appointments (from today to 7 days)
        LocalDateTime weekEnd = today.plusDays(7).atStartOfDay().minusNanos(1);
        List<Appointment> weekAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd);
        long weekCount = weekAppointments.size();

        // Total clients
        long totalClients = clientRepository.findByGarageId(garageId).size();

        // Total vehicles
        long totalVehicles = vehicleRepository.findByGarageId(garageId).size();

        // Pending repair orders
        long pendingRepairOrders = repairOrderRepository.findByGarageId(garageId).stream()
                .filter(ro -> ro.getStatus() == RepairOrderStatus.PENDING)
                .count();

        // Pending quotes
        long pendingQuotes = quoteRepository.findByGarageId(garageId).stream()
                .filter(q -> q.getStatus() == QuoteStatus.DRAFT || q.getStatus() == QuoteStatus.SENT)
                .count();

        // Upcoming appointments (today and future, non-cancelled)
        List<Appointment> upcomingAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd)
                .stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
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
