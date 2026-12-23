import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { map, Observable, of, switchMap } from 'rxjs';
import { Vehicle, VehicleHealth, VehicleRequest } from '../models/vehicle.model';
import { environment } from '../../../environments/environment';

export interface VehiclePage {
  content: Vehicle[];
  totalPages: number;
  totalElements: number;
}

@Injectable({ providedIn: 'root' })
export class VehicleService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  /** Liste paginée du parc. Le back renvoie une Page Spring (`content`, `totalPages`, `totalElements`). */
  getVehicles(garageId: string, page: number, size: number): Observable<VehiclePage> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<VehiclePage>(`${this.apiUrl}/garages/${garageId}/vehicles`, { params });
  }

  /** Recherche libre : immatriculation, VIN, marque, modèle, nom du client. */
  searchVehicles(garageId: string, query: string): Observable<Vehicle[]> {
    const trimmed = query.trim();
    if (!trimmed) return of([]);
    const params = new HttpParams().set('q', trimmed);
    return this.http.get<Vehicle[]>(`${this.apiUrl}/garages/${garageId}/vehicles/search`, { params });
  }

  getVehicle(garageId: string, id: string): Observable<Vehicle> {
    return this.http.get<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}`);
  }

  getVehicleHealth(garageId: string, id: string): Observable<VehicleHealth> {
    return this.http.get<VehicleHealth>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}/health`);
  }

  resolveHealthFinding(garageId: string, vehicleId: string, itemId: string, note?: string): Observable<void> {
    return this.http.patch<void>(
      `${this.apiUrl}/garages/${garageId}/vehicles/${vehicleId}/health/findings/${itemId}/resolve`,
      { note: note || null });
  }

  getVehicleHistory(garageId: string, id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}/history`);
  }

  /** @param bookedVehicleId véhicule du document : réservé en ligne, il peut être sur la fiche d'un autre client */
  getByClient(garageId: string, clientId: string, bookedVehicleId?: string): Observable<Vehicle[]> {
    return this.http.get<Vehicle[]>(`${this.apiUrl}/garages/${garageId}/vehicles/client/${clientId}`).pipe(
      switchMap(vehicles => !bookedVehicleId || vehicles.some(v => v.id === bookedVehicleId)
        ? of(vehicles)
        : this.getVehicle(garageId, bookedVehicleId).pipe(map(vehicle => [...vehicles, vehicle])))
    );
  }

  createVehicle(garageId: string, vehicle: VehicleRequest): Observable<Vehicle> {
    return this.http.post<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles`, vehicle);
  }

  updateVehicle(garageId: string, id: string, vehicle: VehicleRequest): Observable<Vehicle> {
    return this.http.put<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}`, vehicle);
  }

  archiveVehicle(garageId: string, id: string): Observable<Vehicle> {
    return this.http.patch<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}/archive`, {});
  }

  restoreVehicle(garageId: string, id: string): Observable<Vehicle> {
    return this.http.patch<Vehicle>(`${this.apiUrl}/garages/${garageId}/vehicles/${id}/restore`, {});
  }

  getArchivedVehicles(garageId: string): Observable<Vehicle[]> {
    return this.http.get<Vehicle[]>(`${this.apiUrl}/garages/${garageId}/vehicles/archived`);
  }

  searchByPlate(garageId: string, plate: string): Observable<Vehicle[]> {
    const normalized = plate.toUpperCase().replace(/[^A-Z0-9]/g, '');
    if (!normalized) return of([]);
    const params = new HttpParams().set('plate', normalized);
    return this.http.get<Vehicle[]>(`${this.apiUrl}/garages/${garageId}/vehicles/search`, { params });
  }
}
