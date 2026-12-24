export interface Appointment {
  id: string;
  startTime: string;
  endTime: string;
  status: string;
  notes: string;
  clientNotes: string;
  clientFullName: string;
  clientPhone: string;
  vehicleInfo: string;
  serviceName: string;
  serviceDuration: number;
  mechanicFullName: string;
  clientId?: string;
  vehicleId?: string;
  serviceId?: string;
  mechanicId?: string;
  linkedQuoteId?: string;
  linkedQuoteNumber?: string;
  linkedInvoiceId?: string;
  linkedInvoiceNumber?: string;
  linkedRepairOrderId: string;
  linkedRepairOrderNumber: string;
  linkedRepairOrderStatus?: string;
  /** « Rien à facturer », d'après l'atelier. */
  billingWaived?: boolean;
  createdAt: string;
}

/** Fiche du garage qui ressemble à celle de la personne qui a réservé en ligne. */
export interface BookingMatch {
  /** VEHICLE : la voiture du rendez-vous est sur cette fiche. PHONE : même téléphone. */
  reason: 'VEHICLE' | 'PHONE';
  clientId: string;
  clientName: string;
  clientPhone: string | null;
  clientEmail: string | null;
  vehicleLabel: string | null;
  /** Véhicule tel que la personne l'a saisi. */
  declaredVehicle: string | null;
  samePhone: boolean;
  /** Faux si les deux fiches ont chacune des factures émises. */
  mergeable: boolean;
}

/** Terminé, sans OR ni facture : se facture directement depuis le rendez-vous. */
export function isAppointmentToBill(appointment: Appointment): boolean {
  const hasActiveOrder = !!appointment.linkedRepairOrderId && appointment.linkedRepairOrderStatus !== 'CANCELLED';
  return appointment.status === 'COMPLETED' && !appointment.linkedInvoiceId && !appointment.billingWaived && !hasActiveOrder;
}

export interface AppointmentRequest {
  startTime: string;
  serviceId: string;
  clientId?: string;
  vehicleId?: string;
  mechanicId?: string;
  clientNotes?: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  phone?: string;
  registrationNumber?: string;
  vehicleBrand?: string;
  vehicleModel?: string;
}

export interface TimeSlot {
  startTime: string;
  endTime: string;
  available: boolean;
}

export interface NearestSlot {
  date: string;
  startTime: string;
  endTime: string;
}

export interface HoldSlotRequest {
  startTime: string;
  serviceId: string;
  serviceDurationMinutes: number;
  email: string;
  firstName: string;
  lastName: string;
  phone?: string;
  registrationNumber?: string;
  vehicleBrand?: string;
  vehicleModel?: string;
  serialNumber?: string;
  bikeType?: string;
  clientNotes?: string;
  /** Réservation que celle-ci remplace : le client a changé d'heure ou corrigé son adresse. */
  previousSessionToken?: string;
}

export interface HoldSlotResponse {
  sessionToken: string;
  expiresInSeconds: number;
  email: string;
}

/** Réservation qui attend son code, relue depuis le lien de l'e-mail. */
export interface HoldStatus {
  serviceId: string;
  serviceName: string;
  startTime: string;
  endTime: string;
  email: string;
  expiresInSeconds: number;
}

export interface ConfirmBookingRequest {
  sessionToken: string;
  otpCode: string;
}

export interface ClientBookingRequest {
  startTime: string;
  serviceId: string;
  vehicleId?: string;
  registrationNumber?: string;
  vehicleBrand?: string;
  vehicleModel?: string;
  clientNotes?: string;
}

export interface ClientVehicle {
  id: string;
  registrationNumber: string;
  vehicleType?: string;
  serialNumber?: string;
  bikeType?: string | null;
  displayLabel?: string;
  brand: string;
  model: string;
  year?: number;
}

export interface Availability {
  id: string;
  dayOfWeek: string;
  startTime: string;
  endTime: string;
  slotDurationMinutes: number;
  maxConcurrentAppointments: number;
  active: boolean;
}

export interface ClosureDay {
  id: string;
  closureDate: string;
  reason: string;
}

/** Jour férié et sa prochaine date. L'atelier est fermé, sauf s'il a choisi d'ouvrir. */
export interface Holiday {
  key: string;
  label: string;
  nextDate: string;
  open: boolean;
}
