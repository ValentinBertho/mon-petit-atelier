import { Injectable } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, catchError, of, tap, throwError } from 'rxjs';
import {
  offlineRepairOrder, offlineRepairOrderList, saveRepairOrder, saveRepairOrderList
} from '../offline-repair-orders';
import { RepairOrder, RepairOrderRequest } from '../models/repair-order.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class RepairOrderService {
  private readonly apiUrl = environment.apiUrl;

  /** Heure de la copie affichée quand le réseau manque, sinon null. */
  offlineCopyAt: Date | null = null;

  constructor(private http: HttpClient) {}

  getRepairOrders(garageId: string, page: number, size: number): Observable<any> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/repair-orders`, { params }).pipe(
      tap(data => {
        this.offlineCopyAt = null;
        if (page === 0) saveRepairOrderList(garageId, data?.content || []);
      }),
      catchError((error: HttpErrorResponse) => {
        const copy = error.status === 0 && page === 0 ? offlineRepairOrderList(garageId) : null;
        if (!copy) return throwError(() => error);
        this.offlineCopyAt = copy.savedAt;
        return of({ content: copy.orders, totalPages: 1, totalElements: copy.orders.length });
      })
    );
  }

  getRepairOrder(garageId: string, id: string): Observable<RepairOrder> {
    return this.http.get<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}`).pipe(
      tap(ro => {
        this.offlineCopyAt = null;
        saveRepairOrder(garageId, ro);
      }),
      catchError((error: HttpErrorResponse) => {
        const copy = error.status === 0 ? offlineRepairOrder(garageId, id) : null;
        if (!copy) return throwError(() => error);
        this.offlineCopyAt = copy.savedAt;
        return of(copy.order);
      })
    );
  }

  createRepairOrder(garageId: string, request: RepairOrderRequest): Observable<RepairOrder> {
    return this.http.post<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders`, request);
  }

  updateRepairOrder(garageId: string, id: string, request: RepairOrderRequest): Observable<RepairOrder> {
    return this.http.put<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}`, request);
  }

    deleteRepairOrder(garageId: string, id:string):Observable<void>{
        return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}`);
  }

  updateAwaitedPart(garageId: string, id: string,
                    part: { awaitedPart: string | null; partSupplier: string | null; partExpectedDate: string | null }): Observable<RepairOrder> {
    return this.http.patch<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}/awaited-part`, part);
  }

  updateStatus(garageId: string, id: string, status: string, clientSignatureDataUrl?: string): Observable<RepairOrder> {
    const params = new HttpParams().set('status', status);
    const body = clientSignatureDataUrl ? { clientSignatureDataUrl } : null;
    return this.http.patch<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}/status`, body, { params });
  }

  createFromAppointment(garageId: string, appointmentId: string): Observable<RepairOrder> {
    return this.http.post<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/from-appointment/${appointmentId}`, null);
  }

  createFromQuote(garageId: string, quoteId: string): Observable<RepairOrder> {
    return this.http.post<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/from-quote/${quoteId}`, null);
  }

  getByClient(garageId: string, clientId: string): Observable<RepairOrder[]> {
    return this.http.get<RepairOrder[]>(`${this.apiUrl}/garages/${garageId}/clients/${clientId}/repair-orders`);
  }

  getByVehicle(garageId: string, vehicleId: string): Observable<RepairOrder[]> {
    return this.http.get<RepairOrder[]>(`${this.apiUrl}/garages/${garageId}/vehicles/${vehicleId}/repair-orders`);
  }

  sendMessage(garageId: string, id: string, message: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}/message`, { message });
  }

  duplicateRepairOrder(garageId: string, id: string): Observable<RepairOrder> {
    return this.http.post<RepairOrder>(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}/duplicate`, null);
  }

  downloadPdf(garageId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/repair-orders/${id}/pdf`, {
      responseType: 'blob'
    });
  }
}
