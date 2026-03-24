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
  createdAt: string;
}

export interface DayOverview {
  appointments: DayOverviewAppointment[];
  activeRepairOrders: DayOverviewRepairOrder[];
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
}
