import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface ReminderItem {
  type: string;
  channel: string;
  title: string;
  recipient: string;
  recipientEmail: string;
  scheduledFor: string;
  message: string;
}

@Injectable({ providedIn: 'root' })
export class ReminderService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  preview(garageId: string): Observable<ReminderItem[]> {
    return this.http.get<ReminderItem[]>(`${this.apiUrl}/garages/${garageId}/reminders/preview`);
  }

  dispatch(garageId: string): Observable<{ sent: number }> {
    return this.http.post<{ sent: number }>(`${this.apiUrl}/garages/${garageId}/reminders/dispatch`, {});
  }
}
