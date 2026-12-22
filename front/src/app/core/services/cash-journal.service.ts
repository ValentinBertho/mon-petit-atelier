import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CashJournal } from '../models/cash-journal.model';

@Injectable({ providedIn: 'root' })
export class CashJournalService {
  private http = inject(HttpClient);

  getJournal(garageId: string, from: string, to: string): Observable<CashJournal> {
    return this.http.get<CashJournal>(this.url(garageId), { params: this.period(from, to) });
  }

  createArchive(garageId: string, from: string, to: string): Observable<Blob> {
    return this.http.post(`${this.url(garageId)}/archives`, null, { params: this.period(from, to), responseType: 'blob' });
  }

  private url(garageId: string): string {
    return `${environment.apiUrl}/garages/${garageId}/cash-journal`;
  }

  private period(from: string, to: string): HttpParams {
    return new HttpParams().set('from', from).set('to', to);
  }
}
