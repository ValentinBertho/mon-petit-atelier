export interface Vehicle {
  id: string;
  registrationNumber: string;
  vehicleType: string;
  serialNumber: string;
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
  registrationNumber: string;
  vehicleType?: string;
  serialNumber?: string;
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
