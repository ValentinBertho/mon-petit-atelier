import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getUsers(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/users`);
  }

  getUser(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/users/${id}`);
  }

  createUser(data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/users`, data);
  }

  updateUser(id: string, data: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/admin/users/${id}`, data);
  }

  deleteUser(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/users/${id}`);
  }

  toggleUserStatus(id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/users/${id}/toggle-status`, null);
  }

  getGarages(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages`);
  }

  getGarage(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/garages/${id}`);
  }

  createGarage(data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/garages`, data);
  }

  updateGarage(id: string, data: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/admin/garages/${id}`, data);
  }

  deleteGarage(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/garages/${id}`);
  }

  getGarageDeletionSummary(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/garages/${id}/deletion-summary`);
  }

  forceDeleteGarage(id: string, confirmationName: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/garages/${id}/force-delete`, { confirmationName });
  }

  toggleGarageStatus(id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/garages/${id}/toggle-status`, null);
  }

  getPlatformStats(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/stats`);
  }

  getAuditLogs(page = 0, size = 50, action?: string, userId?: string): Observable<any> {
    let params = `page=${page}&size=${size}`;
    if (action) params += `&action=${encodeURIComponent(action)}`;
    if (userId) params += `&userId=${userId}`;
    return this.http.get<any>(`${this.apiUrl}/admin/audit-logs?${params}`);
  }

  getHealth(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/actuator/health`);
  }

  getSystemInfo(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/actuator/info`);
  }

  getMetrics(metric?: string): Observable<any> {
    const path = metric ? `/actuator/metrics/${metric}` : '/actuator/metrics';
    return this.http.get<any>(`${this.apiUrl}${path}`);
  }

  resetDatabase(confirmationPassword: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/reset-database`, { confirmationPassword });
  }

  getGarageModules(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages/${garageId}/modules`);
  }

  toggleGarageModule(garageId: string, module: string, enabled: boolean): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/garages/${garageId}/modules/${module}`, { enabled });
  }

  // ── Gestion clients / véhicules d'un garage (back-office) ──────────────
  getGarageClients(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages/${garageId}/clients`);
  }

  getArchivedClients(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages/${garageId}/clients/archived`);
  }

  deleteClient(garageId: string, clientId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/garages/${garageId}/clients/${clientId}`);
  }

  restoreClient(garageId: string, clientId: string): Observable<void> {
    return this.http.patch<void>(`${this.apiUrl}/admin/garages/${garageId}/clients/${clientId}/restore`, null);
  }

  getGarageVehicles(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages/${garageId}/vehicles`);
  }

  getArchivedVehicles(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages/${garageId}/vehicles/archived`);
  }

  deleteVehicle(garageId: string, vehicleId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/garages/${garageId}/vehicles/${vehicleId}`);
  }

  restoreVehicle(garageId: string, vehicleId: string): Observable<void> {
    return this.http.patch<void>(`${this.apiUrl}/admin/garages/${garageId}/vehicles/${vehicleId}/restore`, null);
  }
}
