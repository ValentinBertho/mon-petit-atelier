import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class VehicleReceptionService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  create(garageId: string, data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/garages/${garageId}/vehicle-receptions`, data);
  }

  getByVehicle(garageId: string, vehicleId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/garages/${garageId}/vehicle-receptions/vehicle/${vehicleId}`);
  }

  getByRepairOrder(garageId: string, repairOrderId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/garages/${garageId}/vehicle-receptions/repair-order/${repairOrderId}`);
  }

  get(garageId: string, id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/vehicle-receptions/${id}`);
  }

  downloadPdf(garageId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/vehicle-receptions/${id}/pdf`, { responseType: 'blob' });
  }

  delete(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/vehicle-receptions/${id}`);
  }
}
