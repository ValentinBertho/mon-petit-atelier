import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface WorkshopRequestPayload {
  workshopName: string;
  contactFirstName: string;
  contactLastName: string;
  email: string;
  phone?: string;
  city?: string;
  message?: string;
  garageType: 'AUTO' | 'MOTO' | 'CYCLE' | 'MULTI';
  /** « Comment nous avez-vous connus ? » : clé connue, précision si « Autre ». */
  referral?: string;
  referralOther?: string;
  /** Valeur de `?source=` lue sur la page d'accueil. */
  campaign?: string;
  /** Jeton anonyme d'un essai sans inscription fait depuis ce navigateur. */
  trialToken?: string;
  /** Champ piège anti-robot, toujours vide pour un humain. */
  website?: string;
  /** Temps passé sur le formulaire, en millisecondes. */
  fillMs?: string;
}

@Injectable({ providedIn: 'root' })
export class WorkshopRequestService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  create(payload: WorkshopRequestPayload): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/public/workshop-requests`, payload);
  }

  list(status?: string): Observable<any[]> {
    let params = new HttpParams();
    if (status) params = params.set('status', status);
    return this.http.get<any[]>(`${this.apiUrl}/admin/workshop-requests`, { params });
  }

  updateStatus(id: string, status: 'PENDING' | 'APPROVED' | 'REJECTED', adminNote?: string): Observable<any> {
    return this.http.patch<any>(`${this.apiUrl}/admin/workshop-requests/${id}/status`, {
      status,
      adminNote: adminNote || ''
    });
  }
}
