import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Appointment,
  AppointmentRequest,
  TimeSlot,
  HoldSlotRequest,
  HoldSlotResponse,
  ConfirmBookingRequest,
  NearestSlot
} from '../models/appointment.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class AppointmentService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getAppointments(garageId: string, date: string): Observable<Appointment[]> {
    const params = new HttpParams().set('date', date);
    return this.http.get<Appointment[]>(`${this.apiUrl}/garages/${garageId}/appointments`, { params });
  }

  /** Tous les RDV d'un client dans l'atelier, du plus récent au plus ancien. */
  getByClient(garageId: string, clientId: string): Observable<Appointment[]> {
    const params = new HttpParams().set('clientId', clientId);
    return this.http.get<Appointment[]>(`${this.apiUrl}/garages/${garageId}/appointments`, { params });
  }

  getWeekAppointments(garageId: string, weekStart: string): Observable<Appointment[]> {
    const params = new HttpParams().set('weekStart', weekStart);
    return this.http.get<Appointment[]>(`${this.apiUrl}/garages/${garageId}/appointments/week`, { params });
  }

  getAvailableSlots(garageId: string, date: string, serviceId: string): Observable<TimeSlot[]> {
    const params = new HttpParams()
      .set('date', date)
      .set('serviceId', serviceId);
    return this.http.get<TimeSlot[]>(`${this.apiUrl}/garages/${garageId}/appointments/slots`, { params });
  }

  getPublicSlots(slug: string, date: string, serviceId: string): Observable<TimeSlot[]> {
    const params = new HttpParams()
      .set('date', date)
      .set('serviceId', serviceId);
    return this.http.get<TimeSlot[]>(`${this.apiUrl}/public/garages/${slug}/slots`, { params });
  }

  createAppointment(garageId: string, request: AppointmentRequest): Observable<Appointment> {
    return this.http.post<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments`, request);
  }

  createPublicAppointment(slug: string, request: AppointmentRequest): Observable<Appointment> {
    return this.http.post<Appointment>(`${this.apiUrl}/public/garages/${slug}/appointments`, request);
  }

  confirmAppointment(garageId: string, id: string): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/confirm`, {});
  }

  startAppointment(garageId: string, id: string): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/start`, {});
  }

  completeAppointment(garageId: string, id: string): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/complete`, {});
  }

  cancelAppointment(garageId: string, id: string): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/cancel`, {});
  }

  /** Client non présenté — distinct d'une annulation, qui elle est prévenue à l'avance. */
  markNoShow(garageId: string, id: string): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/no-show`, {});
  }

  /** « Rien à facturer » sur un rendez-vous terminé, ou retour en arrière. */
  setBillingWaived(garageId: string, id: string, waived: boolean): Observable<Appointment> {
    const params = new HttpParams().set('waived', waived);
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/billing-waived`, null, { params });
  }

  assignMechanic(garageId: string, appointmentId: string, mechanicId: string): Observable<Appointment> {
    const params = new HttpParams().set('mechanicId', mechanicId);
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${appointmentId}/assign-mechanic`, null, { params });
  }

  getAppointment(garageId: string, id: string): Observable<Appointment> {
    return this.http.get<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}`);
  }

  updateAppointmentStatus(garageId: string, id: string, status: string): Observable<Appointment> {
    switch (status) {
      case 'CONFIRMED':
        return this.confirmAppointment(garageId, id);
      case 'IN_PROGRESS':
        return this.startAppointment(garageId, id);
      case 'COMPLETED':
        return this.completeAppointment(garageId, id);
      case 'CANCELLED':
        return this.cancelAppointment(garageId, id);
      case 'NO_SHOW':
        return this.markNoShow(garageId, id);
      default:
        return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}/status`, { status });
    }
  }

  updateAppointment(garageId: string, id: string, data: Partial<AppointmentRequest>): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.apiUrl}/garages/${garageId}/appointments/${id}`, data);
  }

  deleteAppointment(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/appointments/${id}`);
  }

  getAppointmentMessages(garageId: string, appointmentId: string): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/garages/${garageId}/appointments/${appointmentId}/messages`);
  }

  sendAppointmentMessage(garageId: string, appointmentId: string, message: { message: string }): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/garages/${garageId}/appointments/${appointmentId}/messages`, message);
  }

  markAppointmentMessagesAsRead(garageId: string, appointmentId: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/garages/${garageId}/appointments/${appointmentId}/messages/mark-read`, {});
  }

  holdPublicSlot(slug: string, request: HoldSlotRequest): Observable<HoldSlotResponse> {
    return this.http.post<HoldSlotResponse>(
      `${this.apiUrl}/public/garages/${slug}/hold`, request);
  }

  confirmPublicBooking(slug: string, request: ConfirmBookingRequest): Observable<Appointment> {
    return this.http.post<Appointment>(
      `${this.apiUrl}/public/garages/${slug}/confirm`, request);
  }

  resendPublicOtp(slug: string, sessionToken: string): Observable<void> {
    return this.http.post<void>(
      `${this.apiUrl}/public/garages/${slug}/resend-otp`, { sessionToken });
  }

  getNearestPublicSlots(slug: string, requestedDate: string, serviceId: string, maxResults = 5): Observable<NearestSlot[]> {
    const params = new HttpParams()
      .set('requestedDate', requestedDate)
      .set('serviceId', serviceId)
      .set('maxResults', maxResults.toString());
    return this.http.get<NearestSlot[]>(
      `${this.apiUrl}/public/garages/${slug}/nearest-slots`, { params });
  }
}
