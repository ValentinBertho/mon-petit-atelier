package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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
    private final InvoiceRepository invoiceRepository;
    private final com.monpetitatelier.repository.InvoicePaymentRepository invoicePaymentRepository;

    public record DashboardStats(
            long todayAppointments,
            long weekAppointments,
            long totalClients,
            long totalVehicles,
            long pendingRepairOrders,
            long pendingQuotes,
            List<Appointment> upcomingAppointments,
            BigDecimal currentMonthRevenue,
            BigDecimal previousMonthRevenue,
            BigDecimal totalInvoiced,
            BigDecimal totalCollected,
            BigDecimal overdueAmount,
            BigDecimal repairOrderRevenue,
            BigDecimal quoteRevenue,
            BigDecimal miscRevenue
    ) {}

    public DashboardStats getDashboardStats(UUID garageId) {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.atTime(LocalTime.MAX);

        List<Appointment> todayAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, todayEnd);
        long todayCount = todayAppointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .count();

        LocalDateTime weekEnd = today.plusDays(7).atStartOfDay();
        List<Appointment> weekAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd);
        long weekCount = weekAppointments.stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .count();

        long totalClients = clientRepository.countByGarageId(garageId);
        long totalVehicles = vehicleRepository.countByGarageId(garageId);
        long pendingRepairOrders = repairOrderRepository.countByGarageIdAndStatus(garageId, RepairOrderStatus.PENDING);
        long pendingQuotes = quoteRepository.countPendingByGarageId(garageId);

        List<Appointment> upcomingAppointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(garageId, todayStart, weekEnd)
                .stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .sorted((a1, a2) -> a1.getStartTime().compareTo(a2.getStartTime()))
                .limit(10)
                .toList();

        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = monthStart.plusMonths(1).minusDays(1);
        LocalDate previousMonthStart = monthStart.minusMonths(1);
        LocalDate previousMonthEnd = monthStart.minusDays(1);

        BigDecimal currentMonthRevenue = invoiceRepository.sumTurnoverByGarageAndPeriod(garageId, monthStart, monthEnd);
        BigDecimal previousMonthRevenue = invoiceRepository.sumTurnoverByGarageAndPeriod(garageId, previousMonthStart, previousMonthEnd);
        BigDecimal totalInvoiced = invoiceRepository.sumTotalInvoiced(garageId);
        BigDecimal totalCollected = invoiceRepository.sumTotalCollected(garageId);
        BigDecimal overdueAmount = invoiceRepository.sumOverdue(garageId, today);
        BigDecimal repairOrderRevenue = invoiceRepository.sumRepairOrderRevenue(garageId);
        BigDecimal quoteRevenue = invoiceRepository.sumQuoteRevenue(garageId);
        BigDecimal miscRevenue = totalInvoiced.subtract(repairOrderRevenue).subtract(quoteRevenue);

        return new DashboardStats(
                todayCount,
                weekCount,
                totalClients,
                totalVehicles,
                pendingRepairOrders,
                pendingQuotes,
                upcomingAppointments,
                currentMonthRevenue,
                previousMonthRevenue,
                totalInvoiced,
                totalCollected,
                overdueAmount,
                repairOrderRevenue,
                quoteRevenue,
                miscRevenue.max(BigDecimal.ZERO)
        );
    }

    private static final java.util.Map<String, String> PAYMENT_LABELS = java.util.Map.of(
            "CB", "Carte bancaire",
            "VIREMENT", "Virement",
            "ESPECES", "Espèces",
            "CHEQUE", "Chèque",
            "AUTRE", "Autre"
    );

    /**
     * Récap caisse de fin de journée : les sommes réellement encaissées le jour {@code date},
     * groupées par mode de règlement. Les avoirs sont exclus (un remboursement n'est pas une
     * entrée de caisse).
     *
     * <p>Le calcul part du journal des règlements, pas du statut des factures. L'ancienne version
     * ne comptait que les factures {@code PAID} et leur imputait le TTC entier sur le mode du
     * dernier versement : un acompte de 700 € encaissé la semaine précédente était recompté le jour
     * du solde, et un acompte encaissé sur une facture encore partiellement payée n'apparaissait
     * nulle part. Le total affiché ne correspondait donc pas au tiroir-caisse.
     */
    public com.monpetitatelier.dto.response.CashClosingResponse getCashClosing(UUID garageId, LocalDate date) {
        List<com.monpetitatelier.entity.InvoicePayment> payments =
                invoicePaymentRepository.findCashInByGarageAndDate(garageId, date);

        java.util.Map<String, BigDecimal> amountByMethod = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> countByMethod = new java.util.LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;

        for (com.monpetitatelier.entity.InvoicePayment p : payments) {
            String method = p.getPaymentMethod() != null ? p.getPaymentMethod().name() : "AUTRE";
            BigDecimal amount = p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO;
            amountByMethod.merge(method, amount, BigDecimal::add);
            // Un règlement annulé le jour même ne compte plus ; une annulation d'un autre jour ne
            // fait que réduire la somme.
            int count = p.getReversalOf() == null ? 1 : p.getReversalOf().getPaymentDate().equals(date) ? -1 : 0;
            countByMethod.merge(method, count, Integer::sum);
            total = total.add(amount);
        }

        List<com.monpetitatelier.dto.response.CashClosingResponse.Line> lines = amountByMethod.entrySet().stream()
                .filter(e -> e.getValue().signum() != 0 || countByMethod.get(e.getKey()) != 0)
                .map(e -> com.monpetitatelier.dto.response.CashClosingResponse.Line.builder()
                        .method(e.getKey())
                        .label(PAYMENT_LABELS.getOrDefault(e.getKey(), e.getKey()))
                        .amount(e.getValue())
                        .count(countByMethod.getOrDefault(e.getKey(), 0))
                        .build())
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .toList();

        return com.monpetitatelier.dto.response.CashClosingResponse.builder()
                .date(date)
                .total(total)
                .count(countByMethod.values().stream().mapToInt(Integer::intValue).sum())
                .byMethod(lines)
                .build();
    }
}
