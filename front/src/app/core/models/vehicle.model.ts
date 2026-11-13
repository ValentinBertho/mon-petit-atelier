export interface Vehicle {
  id: string;
  registrationNumber: string;
  vehicleType: string;
  serialNumber: string;
  /** Vélos : ROAD, MOUNTAIN, CITY, ELECTRIC, CARGO, OTHER (cf. bike-types.ts). */
  bikeType?: string | null;
  /** « Marque Modèle - plaque », ou « - n° de série » pour un vélo. */
  displayLabel?: string;
  brand: string;
  model: string;
  year: number;
  vin: string;
  fuelType: string;
  mileage: number;
  nextMotDate: string;
  nextServiceDate: string;
  notes: string;
  clientId: string;
  clientFullName: string;
  createdAt: string;
  wasExisting?: boolean;
  archived?: boolean;
  archivedAt?: string;
}

export interface VehicleRequest {
  registrationNumber?: string;
  vehicleType?: string;
  serialNumber?: string;
  bikeType?: string | null;
  brand?: string;
  model?: string;
  year?: number;
  vin?: string;
  fuelType?: string;
  mileage?: number;
  nextMotDate?: string;
  nextServiceDate?: string;
  notes?: string;
  clientId: string;
}

/** Carnet de santé : points d'inspection à suivre et kilométrage relevé. */
export interface VehicleHealthFinding {
  itemId: string;
  category: string;
  label: string;
  status: 'ORANGE' | 'RED';
  notes: string | null;
  photoUrl: string | null;
  /** Première inspection d'affilée où le point était hors du vert. */
  since: string;
  lastSeen: string;
  repairOrderId: string;
  repairOrderNumber: string;
}

export interface MileageReading {
  date: string;
  mileage: number;
  source: 'ENTRY' | 'EXIT' | 'RECEPTION';
  repairOrderId: string | null;
  reference: string | null;
  lowerThanPrevious: boolean;
}

export interface VehicleHealth {
  openFindings: VehicleHealthFinding[];
  mileageHistory: MileageReading[];
  estimatedAnnualMileage: number | null;
}
