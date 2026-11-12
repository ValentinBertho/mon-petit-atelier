import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export interface BookingState {
  garageSlug: string;
  garageName: string;
  serviceId: string;
  serviceName: string;
  serviceDuration: number;
  selectedDate: string;
  selectedSlot: { startTime: string; endTime: string } | null;
  vehicleBrand: string;
  vehicleModel: string;
  registrationNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  clientNotes: string;
  // Vehicle selection (logged-in flow)
  vehicleId: string;
  // OTP / slot hold
  sessionToken: string;
  holdExpiresAt: string;
  maskedEmail: string;
  confirmed: boolean;
}

@Injectable({ providedIn: 'root' })
export class BookingStateService {
  private initialState: BookingState = {
    garageSlug: '',
    garageName: '',
    serviceId: '',
    serviceName: '',
    serviceDuration: 0,
    selectedDate: '',
    selectedSlot: null,
    vehicleBrand: '',
    vehicleModel: '',
    registrationNumber: '',
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    clientNotes: '',
    vehicleId: '',
    sessionToken: '',
    holdExpiresAt: '',
    maskedEmail: '',
    confirmed: false
  };

  private stateSubject = new BehaviorSubject<BookingState>({ ...this.initialState });
  state$ = this.stateSubject.asObservable();

  get state(): BookingState { return this.stateSubject.value; }

  update(partial: Partial<BookingState>): void {
    this.stateSubject.next({ ...this.state, ...partial });
  }

  reset(): void {
    this.stateSubject.next({ ...this.initialState });
  }
}
