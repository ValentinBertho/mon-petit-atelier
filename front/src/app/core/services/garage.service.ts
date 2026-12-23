import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Garage, GaragePublic, GarageServiceModel, PublicPageRequest, WorkshopCatalogItem, WorkshopCatalogItemRequest } from '../models/garage.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class GarageService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getGarage(id: string): Observable<Garage> {
    return this.http.get<Garage>(`${this.apiUrl}/garages/${id}`);
  }

  updateGarage(id: string, garage: any): Observable<Garage> {
    return this.http.put<Garage>(`${this.apiUrl}/garages/${id}`, garage);
  }

  updatePublicPage(id: string, page: PublicPageRequest): Observable<Garage> {
    return this.http.put<Garage>(`${this.apiUrl}/garages/${id}/public-page`, page);
  }

  getPublicGarage(slug: string): Observable<GaragePublic> {
    return this.http.get<GaragePublic>(`${this.apiUrl}/public/garages/${slug}`);
  }

  getServices(garageId: string): Observable<GarageServiceModel[]> {
    return this.http.get<GarageServiceModel[]>(`${this.apiUrl}/garages/${garageId}/services`);
  }

  addService(garageId: string, service: any): Observable<GarageServiceModel> {
    return this.http.post<GarageServiceModel>(`${this.apiUrl}/garages/${garageId}/services`, service);
  }

  updateService(garageId: string, serviceId: string, service: any): Observable<GarageServiceModel> {
    return this.http.put<GarageServiceModel>(`${this.apiUrl}/garages/${garageId}/services/${serviceId}`, service);
  }

  deleteService(garageId: string, serviceId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/services/${serviceId}`);
  }

  getInspectionTemplate(garageId: string): Observable<{ items: { id?: string; category: string; label: string; sortOrder: number }[] }> {
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/inspection-template`);
  }

  saveInspectionTemplate(garageId: string, items: { category: string; label: string; sortOrder: number }[]): Observable<any> {
    return this.http.put(`${this.apiUrl}/garages/${garageId}/inspection-template`, { items });
  }

  getCatalogItems(garageId: string, includeInactive = false): Observable<WorkshopCatalogItem[]> {
    return this.http.get<WorkshopCatalogItem[]>(`${this.apiUrl}/garages/${garageId}/catalog-items?includeInactive=${includeInactive}`);
  }

  addCatalogItem(garageId: string, item: WorkshopCatalogItemRequest): Observable<WorkshopCatalogItem> {
    return this.http.post<WorkshopCatalogItem>(`${this.apiUrl}/garages/${garageId}/catalog-items`, item);
  }

  updateCatalogItem(garageId: string, itemId: string, item: WorkshopCatalogItemRequest): Observable<WorkshopCatalogItem> {
    return this.http.put<WorkshopCatalogItem>(`${this.apiUrl}/garages/${garageId}/catalog-items/${itemId}`, item);
  }

  deleteCatalogItem(garageId: string, itemId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/catalog-items/${itemId}`);
  }

  completeOnboarding(garageId: string): Observable<Garage> {
    return this.http.post<Garage>(`${this.apiUrl}/garages/${garageId}/complete-onboarding`, {});
  }

  sendContactForm(slug: string, form: { name: string; email: string; phone?: string; subject?: string; message: string; website?: string; fillMs?: string }): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/public/garages/${slug}/contact`, form);
  }

  downloadRgpdRegister(garageId: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/rgpd-register`, { responseType: 'blob' });
  }

  exportFec(garageId: string, startDate: string, endDate: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/garages/${garageId}/exports/fec`, {
      params: { startDate, endDate },
      responseType: 'blob'
    });
  }
}

