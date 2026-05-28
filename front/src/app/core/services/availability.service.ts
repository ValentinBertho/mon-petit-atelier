import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, forkJoin, map, of } from 'rxjs';
import { Availability } from '../models/appointment.model';
import { environment } from '../../../environments/environment';

type AvailabilityPayload = Pick<Availability, 'dayOfWeek' | 'startTime' | 'endTime' | 'slotDurationMinutes' | 'maxConcurrentAppointments'>;

@Injectable({ providedIn: 'root' })
export class AvailabilityService {
  private readonly apiUrl = environment.apiUrl;

  constructor(private http: HttpClient) {}

  getAvailabilities(garageId: string): Observable<Availability[]> {
    return this.http.get<Availability[]>(`${this.apiUrl}/garages/${garageId}/availabilities`);
  }

  saveAvailabilities(garageId: string, availabilities: Availability[]): Observable<Availability[]> {
    if (availabilities.length === 0) {
      return of([]);
    }

    const requests = availabilities.map(availability => {
      if (!availability.active) {
        if (this.hasValidId(availability.id)) {
          return this.deleteAvailability(garageId, availability.id).pipe(map(() => null));
        }
        return of(null);
      }

      const payload = this.toPayload(availability);
      if (!this.hasValidId(availability.id)) {
        return this.createAvailability(garageId, payload).pipe(map(created => created));
      }

      return this.updateAvailability(garageId, availability.id, payload).pipe(map(updated => updated));
    });

    return forkJoin(requests).pipe(map(results => results.filter((result): result is Availability => result !== null)));
  }

  createAvailability(garageId: string, availability: AvailabilityPayload): Observable<Availability> {
    return this.http.post<Availability>(`${this.apiUrl}/garages/${garageId}/availabilities`, availability);
  }

  updateAvailability(garageId: string, id: string, availability: AvailabilityPayload): Observable<Availability> {
    return this.http.put<Availability>(`${this.apiUrl}/garages/${garageId}/availabilities/${id}`, availability);
  }

  deleteAvailability(garageId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/garages/${garageId}/availabilities/${id}`);
  }

  private hasValidId(id: string | undefined): id is string {
    return !!id && id !== 'undefined';
  }

  private toPayload(availability: Availability): AvailabilityPayload {
    return {
      dayOfWeek: availability.dayOfWeek,
      startTime: availability.startTime,
      endTime: availability.endTime,
      slotDurationMinutes: availability.slotDurationMinutes,
      maxConcurrentAppointments: availability.maxConcurrentAppointments
    };
  }
}
