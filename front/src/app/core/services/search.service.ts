import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface SearchResults {
  clients: { id: string; firstName: string; lastName: string; email: string; phone: string }[];
  vehicles: { id: string; registrationNumber: string; brand: string; model: string; clientFullName: string }[];
  repairOrders: { id: string; orderNumber: string; clientFullName: string; status: string }[];
  invoices: { id: string; invoiceNumber: string; clientFullName: string; status: string; totalTtc: number }[];
  quotes: { id: string; quoteNumber: string; clientFullName: string; status: string }[];
}

@Injectable({ providedIn: 'root' })
export class SearchService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  search(garageId: string, query: string): Observable<SearchResults> {
    return this.http.get<SearchResults>(`${this.apiUrl}/garages/${garageId}/search`, {
      params: { q: query }
    });
  }
}
