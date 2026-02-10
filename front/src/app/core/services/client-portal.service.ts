import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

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

  getVehicles(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/vehicles`);
  }

  getAppointments(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/appointments`);
  }

  getRepairOrders(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/repair-orders`);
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

  updateQuoteStatus(id: string, status: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/quotes/${id}/status`, null, {
      params: { status }
    });
  }
}
