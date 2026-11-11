import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Quote, QuoteRequest } from '../models/quote.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class QuoteService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getQuotes(garageId: string, page: number, size: number): Observable<any> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/quotes`, { params });
  }

  getQuote(garageId: string, id: string): Observable<Quote> {
    return this.http.get<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}`);
  }

  createQuote(garageId: string, request: QuoteRequest): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes`, request);
  }

  deleteQuote(garageId: string, id:string):Observable<void>{
        return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/quotes/${id}`);
  }

  updateQuote(garageId: string, id: string, request: QuoteRequest): Observable<Quote> {
    return this.http.put<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}`, request);
  }

  updateStatus(garageId: string, id: string, status: string, clientSignatureDataUrl?: string): Observable<Quote> {
    const params = new HttpParams().set('status', status);
    const body = clientSignatureDataUrl ? { clientSignatureDataUrl } : null;
    return this.http.patch<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}/status`, body, { params });
  }

  sendByEmail(garageId: string, id: string): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}/send-email`, null);
  }

  createFromRepairOrder(garageId: string, repairOrderId: string): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/from-repair-order/${repairOrderId}`, null);
  }

  createFromAppointment(garageId: string, appointmentId: string): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/from-appointment/${appointmentId}`, null);
  }

  getByClient(garageId: string, clientId: string): Observable<Quote[]> {
    return this.http.get<Quote[]>(`${this.apiUrl}/garages/${garageId}/clients/${clientId}/quotes`);
  }

  sendMessage(garageId: string, id: string, message: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/garages/${garageId}/quotes/${id}/message`, { message });
  }

  downloadPdf(garageId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/quotes/${id}/pdf`, {
      responseType: 'blob'
    });
  }

  reviseQuote(garageId: string, id: string): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}/revise`, null);
  }

  duplicateQuote(garageId: string, id: string): Observable<Quote> {
    return this.http.post<Quote>(`${this.apiUrl}/garages/${garageId}/quotes/${id}/duplicate`, null);
  }
}
