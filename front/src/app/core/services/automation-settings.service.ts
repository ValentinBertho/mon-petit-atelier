import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface AutomationSettings {
  // Rendez-vous
  appointmentConfirmationEmail: boolean;
  appointmentReminderJ1: boolean;
  appointmentReminderH2: boolean;
  appointmentCancellationNotifyGarage: boolean;
  appointmentCancellationSuggestSlots: boolean;
  // Devis
  quoteAutoSendOnCreation: boolean;
  quoteFollowupJ2: boolean;
  quoteFollowupJ5: boolean;
  // Factures
  invoiceAutoSendOnCreation: boolean;
  invoiceUnpaidReminderJ3: boolean;
  invoiceUnpaidReminderJ7: boolean;
  invoiceUnpaidReminderJ14: boolean;
  // CT
  motReminderEnabled: boolean;
  motReminderDaysBefore: number;
  // Entretien périodique
  maintenanceReminderEnabled: boolean;
  maintenanceReminderDaysBefore: number;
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
