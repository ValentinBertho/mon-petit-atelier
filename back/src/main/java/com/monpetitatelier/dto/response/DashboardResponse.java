package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
}
