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
}

export interface GarageServiceModel {
  id: string;
  name: string;
  description: string;
  durationMinutes: number;
  estimatedPrice: number;
  active: boolean;
}
