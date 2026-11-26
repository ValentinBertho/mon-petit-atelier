import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ClientBookingRequest } from '../models/appointment.model';

@Injectable({ providedIn: 'root' })
export class ClientPortalService {
  private readonly apiUrl = `${environment.apiUrl}/client-portal`;

  constructor(private http: HttpClient) {}

  getDashboard(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/dashboard`);
  }

  getProfile(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/profile`);
  }

  updateProfile(data: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/profile`, data);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/profile/change-password`, {
      currentPassword,
      newPassword
    });
  }

  getVehicles(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/vehicles`);
  }

  createVehicle(vehicle: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/vehicles`, vehicle);
  }

  updateVehicle(id: string, vehicle: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/vehicles/${id}`, vehicle);
  }

  archiveVehicle(id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/vehicles/${id}/archive`, {});
  }

  getAppointments(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/appointments`);
  }

  getAppointment(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/appointments/${id}`);
  }

  getAppointmentMessages(appointmentId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/appointments/${appointmentId}/messages`);
  }

  sendAppointmentMessage(appointmentId: string, message: { message: string }): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/appointments/${appointmentId}/messages`, message);
  }

  markAppointmentMessagesAsRead(appointmentId: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/appointments/${appointmentId}/messages/mark-read`, {});
  }

  getRepairOrders(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/repair-orders`);
  }

  requestQuote(payload: { garageId?: string; vehicleId?: string; message: string }): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/quote-requests`, payload);
  }

  getQuotes(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/quotes`);
  }

  getInvoices(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/invoices`);
  }

  getQuote(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/quotes/${id}`);
  }

  getInvoice(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/invoices/${id}`);
  }

  getRepairOrder(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/repair-orders/${id}`);
  }

  updateQuoteStatus(id: string, status: string, clientSignatureDataUrl?: string, refusalReason?: string): Observable<any> {
    const body = clientSignatureDataUrl || refusalReason ? { clientSignatureDataUrl, refusalReason } : null;
    return this.http.patch<any>(`${this.apiUrl}/quotes/${id}/status`, body, {
      params: { status }
    });
  }

  searchGarages(query?: string, city?: string, garageType?: string): Observable<any[]> {
    let params: any = {};
    if (query) params.query = query;
    if (city) params.city = city;
    if (garageType) params.garageType = garageType;
    return this.http.get<any[]>(`${this.apiUrl}/garages/search`, { params });
  }

  downloadQuotePdf(id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/quotes/${id}/pdf`, {
      responseType: 'blob'
    });
  }

  downloadInvoicePdf(id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/invoices/${id}/pdf`, {
      responseType: 'blob'
    });
  }

  downloadRepairOrderPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/repair-orders/${id}/pdf`, {
      responseType: 'blob'
    });
  }

  getRepairOrderInspectionReport(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/repair-orders/${id}/inspection-report`);
  }

  downloadInspectionReportPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/repair-orders/${id}/inspection-report/pdf`, {
      responseType: 'blob'
    });
  }

  bookAppointment(slug: string, request: ClientBookingRequest): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/garages/${slug}/book`, request);
  }

  exportPersonalData(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/profile/export`);
  }

  deleteAccount(password: string): Observable<any> {
    return this.http.delete<any>(`${this.apiUrl}/profile`, {
      body: { password }
    });
  }

  cancelAppointment(appointmentId: string, reason?: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/appointments/${appointmentId}/cancel`, { reason });
  }

  rescheduleAppointment(appointmentId: string, startTime: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/appointments/${appointmentId}/reschedule`, { startTime });
  }

  getMyReceptions(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/vehicle-receptions`);
  }

  getMyReception(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/vehicle-receptions/${id}`);
  }

  downloadReceptionPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/vehicle-receptions/${id}/pdf`, {
      responseType: 'blob'
    });
  }
}
