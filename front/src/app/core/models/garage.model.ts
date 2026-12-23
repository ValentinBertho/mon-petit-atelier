import { Facade } from '../facade/facade.mjs';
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
  /** Photo de l'atelier en tête de la page publique. */
  coverPhotoUrl?: string | null;
  /** Absente tant que le gérant n'a rien réglé : façade dessinée d'office. */
  facade?: Facade | null;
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
  /** Accord du gérant pour apparaître dans l'annuaire des ateliers. */
  directoryListed?: boolean;
  directoryListedAt?: string | null;
  /** Adresse localisée sur la carte. */
  located?: boolean;
  /** Dernière tentative de localisation : avec located = false, l'adresse est introuvable. */
  geocodedAt?: string | null;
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
  /** Photo de l'atelier en tête de la page publique. */
  coverPhotoUrl?: string | null;
  /** Absente tant que le gérant n'a rien réglé : façade dessinée d'office. */
  facade?: Facade | null;
  services: GarageServiceModel[];
  availabilities: Availability[];
  certifications?: string;
  /** False quand le module BOOKING est désactivé : la vitrine reste visible, pas la réservation. */
  bookingEnabled?: boolean;
  /** AUTO, MOTO, CYCLE, MULTI. */
  garageType?: string;
  /** Fermetures des soixante prochains jours, jours fériés compris. */
  upcomingClosures?: PublicClosure[];
}

/** Ce que règle l'écran « Ma page ». Un champ vide efface. */
export interface PublicPageRequest {
  facade: Facade | null;
  coverPhotoUrl: string | null;
  logoUrl: string | null;
  description: string | null;
  certifications: string | null;
}

export interface PublicClosure {
  date: string;
  /** Nom du jour férié, absent pour un jour fermé par l'atelier. */
  holiday: string | null;
}

export interface GarageServiceModel {
  id: string;
  name: string;
  description: string;
  durationMinutes: number;
  /** Prix TTC. Absent : « Sur devis ». */
  estimatedPrice: number | null;
  active: boolean;
  /** Catégorie commune (SERVICE_CATEGORIES), facultative. */
  category?: string | null;
}

/** Ligne de la liste de prix de l'atelier (Paramètres > Tarifs). */
export interface WorkshopCatalogItem {
  id: string;
  name: string;
  description?: string;
  defaultPriceHt: number | null;
  priceTtc: number | null;
  tvaRate: number;
  lineType: "PART" | "LABOR" | "OTHER";
  active: boolean;
  /** Proposée à l'agenda et à la réservation en ligne. */
  bookable: boolean;
  durationMinutes?: number | null;
  category?: string | null;
  createdAt: string;
}

export interface WorkshopCatalogItemRequest {
  name: string;
  description?: string;
  /** Un seul des deux prix est envoyé, l'API calcule l'autre. */
  defaultPriceHt?: number | null;
  priceTtc?: number | null;
  tvaRate: number;
  lineType: "PART" | "LABOR" | "OTHER";
  active?: boolean;
  bookable?: boolean;
  durationMinutes?: number | null;
  category?: string | null;
}
