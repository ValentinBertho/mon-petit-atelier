export interface Client {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  addressLine1: string;
  zipCode: string;
  city: string;
  companyName?: string;
  siren?: string;
  vatNumber?: string;
  notes: string;
  vehicleCount: number;
  createdAt: string;
  wasExisting?: boolean;
  archived?: boolean;
  archivedAt?: string;
}

export interface ClientRequest {
  firstName: string;
  lastName: string;
  email?: string;
  phone?: string;
  addressLine1?: string;
  zipCode?: string;
  city?: string;
  companyName?: string;
  siren?: string;
  vatNumber?: string;
  notes?: string;
  consentGiven: boolean;
}
