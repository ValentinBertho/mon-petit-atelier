import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Vehicle, VehicleRequest } from '../models/vehicle.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class VehicleService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getVehicles(garageId: string, page: number, size: number): Observable<any> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/vehicles`, { params });
  }

  getVehicle(garageId: string, id: string): Observable<Vehicle> {
    return this.http.get<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}`);
  }

  getByClient(garageId: string, clientId: string): Observable<Vehicle[]> {
    return this.http.get<Vehicle[]>(`${this.apiUrl}/garages/${garageId}/clients/${clientId}/vehicles`);
  }

  createVehicle(garageId: string, vehicle: VehicleRequest): Observable<Vehicle> {
    return this.http.post<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles`, vehicle);
  }

  updateVehicle(garageId: string, id: string, vehicle: VehicleRequest): Observable<Vehicle> {
    return this.http.put<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}`, vehicle);
  }

  deleteVehicle(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}`);
  }
}
