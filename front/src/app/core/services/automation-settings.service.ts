import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface AutomationSettings {
  sendAppointmentConfirmationEmail: boolean;
  sendAppointmentReminderJ1: boolean;
  sendAppointmentReminderH2: boolean;
  sendQuoteOnCreation: boolean;
  sendQuoteFollowup: boolean;
  sendInvoiceOnCreation: boolean;
  sendInvoiceUnpaidReminder: boolean;
  sendMotReminder: boolean;
  motReminderDaysBefore: number;
  suggestSlotsOnClientCancel: boolean;
}

@Injectable({ providedIn: 'root' })
export class AutomationSettingsService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getSettings(garageId: string): Observable<AutomationSettings> {
    return this.http.get<AutomationSettings>(`${this.apiUrl}/garages/${garageId}/automation-settings`);
  }

  updateSettings(garageId: string, settings: AutomationSettings): Observable<AutomationSettings> {
    return this.http.put<AutomationSettings>(`${this.apiUrl}/garages/${garageId}/automation-settings`, settings);
  }
}
