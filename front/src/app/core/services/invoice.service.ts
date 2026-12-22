import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Invoice, InvoiceRequest, CreditNoteRequest } from '../models/invoice.model';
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

  updateStatus(garageId: string, id: string, status: string, paymentInfo?: { paymentMethod?: string; paymentDate?: string }): Observable<Invoice> {
    const params = new HttpParams().set('status', status);
    return this.http.patch<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/status`, paymentInfo || null, { params });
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

  exportSalesJournal(garageId: string, from?: string, to?: string): Observable<Blob> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get(`${this.apiUrl}/garages/${garageId}/invoices/export`, { responseType: 'blob', params });
  }

  sendMessage(garageId: string, id: string, message: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/message`, { message });
  }

  applyDeposit(garageId: string, id: string, depositAmount: number, paymentMethod: string,
               paymentDate?: string): Observable<Invoice> {
    return this.http.patch<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/deposit`,
      { depositAmount, paymentMethod, paymentDate: paymentDate || null });
  }

  /** Règlement saisi par erreur : il reste enregistré, une ligne inverse le compense. */
  cancelPayment(garageId: string, id: string, paymentId: string, reason: string): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/payments/${paymentId}/cancel`, { reason });
  }

  downloadPdf(garageId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/invoices/${id}/pdf`, {
      responseType: 'blob'
    });
  }

  createCreditNote(garageId: string, invoiceId: string, req?: CreditNoteRequest): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${invoiceId}/credit-note`, req || null);
  }

  /** Sans `notify`, l'atelier décide (Paramètres > Automatisations > envoi de la facture à l'émission). */
  issueInvoice(garageId: string, id: string, notify?: boolean): Observable<Invoice> {
    const query = notify === undefined ? '' : `?notify=${notify}`;
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/issue${query}`, null);
  }

  cancelInvoice(garageId: string, id: string): Observable<Invoice> {
    return this.http.post<Invoice>(`${this.apiUrl}/garages/${garageId}/invoices/${id}/cancel`, null);
  }
}
