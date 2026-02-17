import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Invoice, InvoiceRequest } from '../models/invoice.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class InvoiceService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getInvoices(garageId: string, page: number, size: number): Observable<any> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/invoices`, { params });
  }

  getInvoice(garageId: string, id: string): Observable<Invoice> {
    return this.http.get<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}`);
  }

  createInvoice(garageId: string, request: InvoiceRequest): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices`, request);
  }

  updateStatus(garageId: string, id: string, status: string): Observable<Invoice> {
    const params = new HttpParams().set('status', status);
    return this.http.patch<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/status`, null, { params });
  }

  sendByEmail(garageId: string, id: string): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/send-email`, null);
  }

  createFromRepairOrder(garageId: string, repairOrderId: string): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/from-repair-order/${repairOrderId}`, null);
  }

  createFromQuote(garageId: string, quoteId: string): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/from-quote/${quoteId}`, null);
  }

  getByClient(garageId: string, clientId: string): Observable<Invoice[]> {
    return this.http.get<Invoice[]>(`${this.apiUrl}/garages/${garageId}/clients/${clientId}/invoices`);
  }

  exportSalesJournal(garageId: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/invoices/export`, { responseType: 'blob' });
  }

  downloadPdf(garageId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/invoices/${id}/pdf`, {
      responseType: 'blob'
    });
  }
}
