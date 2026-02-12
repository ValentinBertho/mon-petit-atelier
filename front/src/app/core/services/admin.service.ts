import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getUsers(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/users`);
  }

  getUser(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/users/${id}`);
  }

  createUser(data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/users`, data);
  }

  updateUser(id: string, data: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/admin/users/${id}`, data);
  }

  deleteUser(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/users/${id}`);
  }

  toggleUserStatus(id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/users/${id}/toggle-status`, null);
  }

  getGarages(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/admin/garages`);
  }

  getGarage(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/admin/garages/${id}`);
  }

  createGarage(data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/admin/garages`, data);
  }

  updateGarage(id: string, data: any): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/admin/garages/${id}`, data);
  }

  deleteGarage(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/admin/garages/${id}`);
  }

  toggleGarageStatus(id: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/garages/${id}/toggle-status`, null);
  }
}
