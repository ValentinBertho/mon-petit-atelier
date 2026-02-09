import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Availability } from '../models/appointment.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AvailabilityService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getAvailabilities(garageId: string): Observable<Availability[]> {
    return this.http.get<Availability[]>(`${this.apiUrl}/garages/${garageId}/availabilities`);
  }

  saveAvailabilities(garageId: string, availabilities: Availability[]): Observable<Availability[]> {
    return this.http.put<Availability[]>(`${this.apiUrl}/garages/${garageId}/availabilities`, availabilities);
  }

  createAvailability(garageId: string, availability: Partial<Availability>): Observable<Availability> {
    return this.http.post<Availability>(`${this.apiUrl}/garages/${garageId}/availabilities`, availability);
  }

  updateAvailability(garageId: string, id: string, availability: Partial<Availability>): Observable<Availability> {
    return this.http.put<Availability>(`${this.apiUrl}/garages/${garageId}/availabilities/${id}`, availability);
  }

  deleteAvailability(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/availabilities/${id}`);
  }
}
