import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Client, ClientRequest } from '../models/client.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class ClientService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getClients(garageId: string, page: number, size: number): Observable<any> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<any>(`${this.apiUrl}/garages/${garageId}/clients`, { params });
  }

  searchClients(garageId: string, query: string): Observable<Client[]> {
    const params = new HttpParams().set('q', query);
    return this.http.get<Client[]>(`${this.apiUrl}/garages/${garageId}/clients/search`, { params });
  }

  getClient(garageId: string, id: string): Observable<Client> {
    return this.http.get<Client>(`${this.apiUrl}/garages/${garageId}/clients/${id}`);
  }

  createClient(garageId: string, client: ClientRequest): Observable<Client> {
    return this.http.post<Client>(`${this.apiUrl}/garages/${garageId}/clients`, client);
  }

  updateClient(garageId: string, id: string, client: ClientRequest): Observable<Client> {
    return this.http.put<Client>(`${this.apiUrl}/garages/${garageId}/clients/${id}`, client);
  }

  archiveClient(garageId: string, id: string): Observable<Client> {
    return this.http.patch<Client>(`${this.apiUrl}/garages/${garageId}/clients/${id}/archive`, {});
  }

  restoreClient(garageId: string, id: string): Observable<Client> {
    return this.http.patch<Client>(`${this.apiUrl}/garages/${garageId}/clients/${id}/restore`, {});
  }

  getArchivedClients(garageId: string): Observable<Client[]> {
    return this.http.get<Client[]>(`${this.apiUrl}/garages/${garageId}/clients/archived`);
  }
}
