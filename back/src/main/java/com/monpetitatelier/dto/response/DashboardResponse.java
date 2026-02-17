package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {

    private long todayAppointments;

    private long weekAppointments;

    private long totalClients;

    private long totalVehicles;

    private long pendingRepairOrders;

    private long pendingQuotes;

    private List<AppointmentResponse> upcomingAppointments;

    private BigDecimal currentMonthRevenue;

    private BigDecimal previousMonthRevenue;

    private BigDecimal totalInvoiced;

    private BigDecimal totalCollected;

    private BigDecimal overdueAmount;

    private BigDecimal repairOrderRevenue;

    private BigDecimal quoteRevenue;

    private BigDecimal miscRevenue;
}
