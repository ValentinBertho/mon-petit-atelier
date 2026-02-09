import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class MechanicService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getMechanics(garageId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/garages/${garageId}/mechanics`);
  }

  addMechanic(garageId: string, data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/garages/${garageId}/mechanics`, data);
  }

  toggleMechanicStatus(garageId: string, id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/garages/${garageId}/mechanics/${id}/toggle-status`, null);
  }

  deleteMechanic(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/mechanics/${id}`);
  }
}
