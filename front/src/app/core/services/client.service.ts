import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Client, ClientRequest } from '../models/client.model';
import { ClientMatch, CounterIntakeRequest, CounterIntakeResponse } from '../models/counter-intake.model';
import { ClientImport, ClientImportCancellation, ClientImportPreview } from '../models/client-import.model';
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

  /** Fiches qui ressemblent à la saisie : nom, téléphone, plaque, n° de série, marque. */
  lookupClients(garageId: string, query: string): Observable<ClientMatch[]> {
    const params = new HttpParams().set('q', query);
    return this.http.get<ClientMatch[]>(`${this.apiUrl}/garages/${garageId}/clients/lookup`, { params });
  }

  /** À appeler avant de créer une fiche : même plaque, même téléphone ou même nom déjà connus. */
  findKnownClients(garageId: string, criteria: { name?: string; phone?: string; plate?: string }): Observable<ClientMatch[]> {
    let params = new HttpParams();
    Object.entries(criteria).forEach(([key, value]) => { if (value?.trim()) params = params.set(key, value.trim()); });
    return this.http.get<ClientMatch[]>(`${this.apiUrl}/garages/${garageId}/clients/known`, { params });
  }

  /** Accueil au comptoir : client, véhicule et devis ou réparation, enregistrés ensemble ou pas du tout. */
  openCounterIntake(garageId: string, request: CounterIntakeRequest): Observable<CounterIntakeResponse> {
    return this.http.post<CounterIntakeResponse>(`${this.apiUrl}/garages/${garageId}/counter-intakes`, request);
  }

  /** Relit un fichier de clients sans rien enregistrer. `fields` : contenu choisi pour chaque colonne. */
  previewImport(garageId: string, file: File, fields?: string): Observable<ClientImportPreview> {
    return this.http.post<ClientImportPreview>(`${this.apiUrl}/garages/${garageId}/client-imports/preview`, this.importForm(file, fields));
  }

  runImport(garageId: string, file: File, fields: string): Observable<ClientImport> {
    return this.http.post<ClientImport>(`${this.apiUrl}/garages/${garageId}/client-imports`, this.importForm(file, fields));
  }

  getImports(garageId: string): Observable<ClientImport[]> {
    return this.http.get<ClientImport[]>(`${this.apiUrl}/garages/${garageId}/client-imports`);
  }

  cancelImport(garageId: string, id: string): Observable<ClientImportCancellation> {
    return this.http.post<ClientImportCancellation>(`${this.apiUrl}/garages/${garageId}/client-imports/${id}/cancel`, {});
  }

  private importForm(file: File, fields?: string): FormData {
    const form = new FormData();
    form.append('file', file);
    if (fields !== undefined) form.append('fields', fields);
    return form;
  }
}
