import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface AutomationSettings {
  // Rendez-vous
  appointmentConfirmationEmail: boolean;
  appointmentReminderJ1: boolean;
  appointmentReminderH2: boolean;
  appointmentCancellationNotifyGarage: boolean;
  appointmentCancellationSuggestSlots: boolean;
  bookingAutoConfirm: boolean;
  // Devis
  quoteAutoSendOnCreation: boolean;
  quoteFollowupJ2: boolean; // relance J+2 + rappels expiration J-7 et J-1
  // Factures
  invoiceAutoSendOnCreation: boolean;
  invoiceUnpaidReminderJ3: boolean;
  invoiceUnpaidReminderJ7: boolean;
  invoiceUnpaidReminderJ14: boolean;
  invoiceUnpaidReminderJ30: boolean;
  // CT
  motReminderEnabled: boolean;
  motReminderDaysBefore: number;
  // Entretien périodique
  maintenanceReminderEnabled: boolean;
  /** Relance du client sur les points d'inspection restés à suivre (carnet de santé). */
  healthReminderEnabled: boolean;
  maintenanceReminderDaysBefore: number;
  // SMS (Twilio)
  smsEnabled: boolean;
  smsReminderJ1: boolean;
  smsConfirmation: boolean;
  smsVehicleReady: boolean;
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

  sendTestEmail(garageId: string, templateType: string, recipientEmail: string): Observable<void> {
    const params = new HttpParams()
      .set('templateType', templateType)
      .set('recipientEmail', recipientEmail);
    return this.http.post<void>(`${this.apiUrl}/garages/${garageId}/automation-settings/test-email`, null, { params });
  }
}
