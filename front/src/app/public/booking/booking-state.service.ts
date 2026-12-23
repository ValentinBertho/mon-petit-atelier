import { Injectable, inject } from '@angular/core';
import { BehaviorSubject } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { HoldSlotResponse } from '../../core/models/appointment.model';

const PREFIX = 'mpa-booking:';
const RETENTION_MS = 60 * 60 * 1000;
/** Validité d'un code, si l'API ne la donne pas. */
const CODE_SECONDS = 10 * 60;

export type BookingStep = 'slot' | 'vehicle' | 'client' | 'otp';

export interface BookingState {
  garageSlug: string;
  garageName: string;
  garagePhone: string;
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
  rgpdConsent: boolean;
  // Vehicle selection (logged-in flow)
  vehicleId: string;
  // OTP / slot hold
  sessionToken: string;
  /** Fin de validité du code, à l'heure de l'appareil (ms). */
  holdExpiresAt: number;
  maskedEmail: string;
  confirmed: boolean;
  /** Rendu par l'API : PENDING tant que l'atelier n'a pas confirmé, CONFIRMED s'il confirme d'office. */
  appointmentId: string;
  appointmentStatus: string;
}

/**
 * Réservation en cours, gardée une heure sur l'appareil : le client part lire son code dans sa
 * messagerie, son téléphone recharge la page, il revient au même endroit.
 */
@Injectable({ providedIn: 'root' })
export class BookingStateService {
  private authService = inject(AuthService);

  private initialState: BookingState = {
    garageSlug: '',
    garageName: '',
    garagePhone: '',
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
    rgpdConsent: false,
    vehicleId: '',
    sessionToken: '',
    holdExpiresAt: 0,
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

  /** Étape où reprendre une réservation commencée, `null` s'il n'y a rien à reprendre. */
  get resumeStep(): BookingStep | null {
    const s = this.state;
    if (s.confirmed || !s.serviceId) return null;
    if (s.sessionToken) return 'otp';
    if (!s.selectedSlot) return 'slot';
    // Un client connecté réserve dès l'étape du véhicule, ses coordonnées sont connues.
    return this.hasVehicle && s.firstName && !this.authService.isClient() ? 'client' : 'vehicle';
  }

  /** « Vidange, jeudi 24 décembre à 09:00 » */
  get summary(): string {
    const { serviceName, selectedDate, selectedSlot } = this.state;
    if (!selectedSlot) return serviceName;
    const day = new Date(selectedDate + 'T00:00:00')
      .toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });
    return `${serviceName}, ${day} à ${selectedSlot.startTime.split('T').pop()!.substring(0, 5)}`;
  }

  /** En arrivant sur une page du garage : reprend ce qui a été commencé chez lui. */
  open(slug: string): void {
    if (this.state.garageSlug !== slug) {
      this.stateSubject.next({ ...this.initialState, ...this.read(PREFIX + slug), garageSlug: slug });
    }
  }

  update(partial: Partial<BookingState>): void {
    this.stateSubject.next({ ...this.state, ...partial });
    this.save();
  }

  /** Un code vient de partir : sa durée compte, pas l'heure du serveur, le téléphone peut être mal réglé. */
  hold(response: HoldSlotResponse | null): void {
    this.update({
      sessionToken: response?.sessionToken ?? this.state.sessionToken,
      maskedEmail: response?.email ?? this.state.maskedEmail,
      holdExpiresAt: Date.now() + (response?.expiresInSeconds ?? CODE_SECONDS) * 1000
    });
  }

  reset(): void {
    localStorage.removeItem(PREFIX + this.state.garageSlug);
    this.stateSubject.next({ ...this.initialState, garageSlug: this.state.garageSlug });
  }

  /** Au démarrage de l'application : rien ne reste sur l'appareil au-delà d'une heure. */
  purge(): void {
    Object.keys(localStorage)
      .filter(key => key.startsWith(PREFIX) && !this.read(key))
      .forEach(key => localStorage.removeItem(key));
  }

  private save(): void {
    if (!this.state.garageSlug) return;
    // Une fois envoyée, il n'en reste que le récapitulatif, sans les coordonnées.
    const state: BookingState = this.state.confirmed
      ? { ...this.state, firstName: '', lastName: '', email: '', phone: '', maskedEmail: '', clientNotes: '' }
      : this.state;
    try {
      localStorage.setItem(PREFIX + state.garageSlug, JSON.stringify({ savedAt: Date.now(), state }));
    } catch {
      // Stockage plein ou refusé : la réservation continue, sans filet.
    }
  }

  private read(key: string): Partial<BookingState> | null {
    try {
      const saved = JSON.parse(localStorage.getItem(key) ?? 'null');
      return Date.now() - saved.savedAt < RETENTION_MS ? saved.state : null;
    } catch {
      return null;
    }
  }
}
