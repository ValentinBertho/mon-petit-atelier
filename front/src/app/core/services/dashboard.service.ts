import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { DashboardStats } from '../models/dashboard.model';
import { environment } from '../../../environments/environment';

export interface DayOverviewAppointment {
  id: string;
  startTime: string;
  endTime: string;
  status: string;
  clientFullName: string;
  vehicleInfo: string;
  vehicleId?: string;
  serviceName: string;
  mechanicFullName: string;
}

export interface DayOverviewRepairOrder {
  id: string;
  orderNumber: string;
  status: string;
  description: string;
  clientFullName: string;
  vehicleInfo: string;
  mechanicFullName: string;
  mechanicId?: string;
  createdAt: string;
}

export interface DayOverview {
  appointments: DayOverviewAppointment[];
  activeRepairOrders: DayOverviewRepairOrder[];
  /** Travaux terminés, pas encore facturés : véhicules à rendre. */
  readyRepairOrders?: DayOverviewRepairOrder[];
}

export interface CashClosingLine {
  method: string;
  label: string;
  amount: number;
  count: number;
}

export interface CashClosing {
  date: string;
  total: number;
  count: number;
  byMethod: CashClosingLine[];
}

export interface AttentionItem {
  type: string;
  severity: 'HIGH' | 'MEDIUM';
  title: string;
  detail: string;
  targetType: 'REPAIR_ORDER' | 'QUOTE' | 'INVOICE' | 'APPOINTMENT' | 'SETTINGS' | 'CASH_ARCHIVE';
  targetId: string;
  since: string | null;
  clientPhone?: string | null;
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getDashboardStats(garageId: string): Observable<DashboardStats> {
    return this.http.get<DashboardStats>(`${this.apiUrl}/garages/${garageId}/dashboard`);
  }

  getDayOverview(garageId: string, date?: string): Observable<DayOverview> {
    const params = date ? `?date=${date}` : '';
    return this.http.get<DayOverview>(`${this.apiUrl}/garages/${garageId}/dashboard/day-overview${params}`);
  }

  getAttention(garageId: string): Observable<AttentionItem[]> {
    return this.http.get<AttentionItem[]>(`${this.apiUrl}/garages/${garageId}/dashboard/attention`);
  }

  getCashClosing(garageId: string, date?: string): Observable<CashClosing> {
    const params = date ? `?date=${date}` : '';
    return this.http.get<CashClosing>(`${this.apiUrl}/garages/${garageId}/dashboard/cash-closing${params}`);
  }
}
