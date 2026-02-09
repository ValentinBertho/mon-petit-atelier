import { Appointment } from './appointment.model';

export interface DashboardStats {
  todayAppointments: number;
  weekAppointments: number;
  totalClients: number;
  totalVehicles: number;
  pendingRepairOrders: number;
  pendingQuotes: number;
  upcomingAppointments: Appointment[];
}
