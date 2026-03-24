import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface RepairOrderTemplateLine {
  id?: string;
  description: string;
  quantity: number;
  unitPrice: number;
  tvaRate?: number;
  lineType: string;
}

export interface RepairOrderTemplate {
  id: string;
  name: string;
  description?: string;
  lines: RepairOrderTemplateLine[];
}

export interface RepairOrderTemplateRequest {
  name: string;
  description?: string;
  lines: RepairOrderTemplateLine[];
}

@Injectable({ providedIn: 'root' })
export class RepairOrderTemplateService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getTemplates(garageId: string): Observable<RepairOrderTemplate[]> {
    return this.http.get<RepairOrderTemplate[]>(`${this.apiUrl}/garages/${garageId}/repair-order-templates`);
  }

  createTemplate(garageId: string, request: RepairOrderTemplateRequest): Observable<RepairOrderTemplate> {
    return this.http.post<RepairOrderTemplate>(`${this.apiUrl}/garages/${garageId}/repair-order-templates`, request);
  }

  updateTemplate(garageId: string, id: string, request: RepairOrderTemplateRequest): Observable<RepairOrderTemplate> {
    return this.http.put<RepairOrderTemplate>(`${this.apiUrl}/garages/${garageId}/repair-order-templates/${id}`, request);
  }

  deleteTemplate(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/repair-order-templates/${id}`);
  }
}
