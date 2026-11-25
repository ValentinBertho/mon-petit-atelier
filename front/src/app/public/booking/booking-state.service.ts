import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export interface BookingState {
  garageSlug: string;
  garageName: string;
  /** CYCLE : le client décrit son vélo (type, marque, n° de série) au lieu d'une plaque. */
  garageType: string;
  serviceId: string;
  serviceName: string;
  serviceDuration: number;
  selectedDate: string;
  selectedSlot: { startTime: string; endTime: string } | null;
  vehicleBrand: string;
  vehicleModel: string;
  registrationNumber: string;
  serialNumber: string;
  bikeType: string;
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
  /** Rendu par l'API : PENDING tant que l'atelier n'a pas confirmé, CONFIRMED s'il confirme d'office. */
  appointmentId: string;
  appointmentStatus: string;
}

@Injectable({ providedIn: 'root' })
export class BookingStateService {
  private initialState: BookingState = {
    garageSlug: '',
    garageName: '',
    garageType: '',
    serviceId: '',
    serviceName: '',
    serviceDuration: 0,
    selectedDate: '',
    selectedSlot: null,
    vehicleBrand: '',
    vehicleModel: '',
    registrationNumber: '',
    serialNumber: '',
    bikeType: '',
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    clientNotes: '',
    vehicleId: '',
    sessionToken: '',
    holdExpiresAt: '',
    maskedEmail: '',
    confirmed: false,
    appointmentId: '',
    appointmentStatus: ''
  };

  private stateSubject = new BehaviorSubject<BookingState>({ ...this.initialState });
  state$ = this.stateSubject.asObservable();

  get state(): BookingState { return this.stateSubject.value; }

  get isBike(): boolean {
    return this.state.garageType === 'CYCLE';
  }

  /** Le véhicule est décrit : une plaque pour une auto ; type, marque ou n° de série pour un vélo. */
  get hasVehicle(): boolean {
    const s = this.state;
    if (this.isBike) {
      return !!(s.bikeType || s.vehicleBrand || s.serialNumber || s.vehicleId);
    }
    return !!s.registrationNumber;
  }

  update(partial: Partial<BookingState>): void {
    this.stateSubject.next({ ...this.state, ...partial });
  }

  reset(): void {
    this.stateSubject.next({ ...this.initialState });
  }
}
