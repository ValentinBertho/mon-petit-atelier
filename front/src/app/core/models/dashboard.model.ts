import { Appointment } from './appointment.model';

export interface DashboardStats {
  todayAppointments: number;
  weekAppointments: number;
  totalClients: number;
  totalVehicles: number;
  pendingRepairOrders: number;
  pendingQuotes: number;
  upcomingAppointments: Appointment[];
  currentMonthRevenue: number;
  previousMonthRevenue: number;
  totalInvoiced: number;
  totalCollected: number;
  overdueAmount: number;
  repairOrderRevenue: number;
  quoteRevenue: number;
  miscRevenue: number;
}
