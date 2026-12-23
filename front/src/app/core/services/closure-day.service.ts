import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ClosureDay, Holiday } from '../models/appointment.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class ClosureDayService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getClosureDays(garageId: string): Observable<ClosureDay[]> {
    return this.http.get<ClosureDay[]>(`${this.apiUrl}/garages/${garageId}/closure-days`);
  }

  addClosureDay(garageId: string, data: { closureDate: string; reason: string }): Observable<ClosureDay> {
    return this.http.post<ClosureDay>(`${this.apiUrl}/garages/${garageId}/closure-days`, data);
  }

  deleteClosureDay(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/closure-days/${id}`);
  }

  getHolidays(garageId: string): Observable<Holiday[]> {
    return this.http.get<Holiday[]>(`${this.apiUrl}/garages/${garageId}/closure-days/holidays`);
  }

  setHolidayOpen(garageId: string, key: string, open: boolean): Observable<Holiday[]> {
    return this.http.put<Holiday[]>(`${this.apiUrl}/garages/${garageId}/closure-days/holidays/${key}`, null, { params: { open } });
  }
}
