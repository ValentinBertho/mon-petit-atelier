import { Availability } from './appointment.model';

export interface Garage {
  id: string;
  name: string;
  siret: string;
  addressLine1: string;
  addressLine2: string;
  zipCode: string;
  city: string;
  phone: string;
  email: string;
  description: string;
  slug: string;
  logoUrl: string;
  active: boolean;
  garageType: string;
  subscriptionPlan: string;
  defaultTvaRate: number;
  allowedTvaRates: number[];
  tvaIntracommunautaire?: string;
  vatExempt?: boolean;
  vatOnDebits?: boolean;
  mediatorName?: string;
  mediatorUrl?: string;
  rcs?: string;
  rcsCity?: string;
  capitalSocial?: string;
  iban?: string;
  bic?: string;
  certifications?: string;
  legalForm?: string;
  onboardingCompleted: boolean;
  activeModules?: string[];
  createdAt: string;
}

export interface GaragePublic {
  name: string;
  slug: string;
  addressLine1: string;
  zipCode: string;
  city: string;
  phone: string;
  email: string;
  description: string;
  logoUrl: string;
  services: GarageServiceModel[];
  availabilities: Availability[];
  certifications?: string;
  /** False quand le module BOOKING est désactivé : la vitrine reste visible, pas la réservation. */
  bookingEnabled?: boolean;
}

export interface GarageServiceModel {
  id: string;
  name: string;
  description: string;
  durationMinutes: number;
  estimatedPrice: number;
  active: boolean;
}


export interface WorkshopCatalogItem {
  id: string;
  name: string;
  description?: string;
  defaultPriceHt: number;
  tvaRate: number;
  lineType: "PART" | "LABOR" | "OTHER";
  active: boolean;
  createdAt: string;
}

export interface WorkshopCatalogItemRequest {
  name: string;
  description?: string;
  defaultPriceHt: number;
  tvaRate: number;
  lineType: "PART" | "LABOR" | "OTHER";
  active?: boolean;
}
