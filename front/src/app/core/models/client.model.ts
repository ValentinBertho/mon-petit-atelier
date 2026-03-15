export interface Client {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  addressLine1: string;
  zipCode: string;
  city: string;
  notes: string;
  vehicleCount: number;
  createdAt: string;
  wasExisting?: boolean;
}

export interface ClientRequest {
  firstName: string;
  lastName: string;
  email?: string;
  phone?: string;
  addressLine1?: string;
  zipCode?: string;
  city?: string;
  notes?: string;
  consentGiven: boolean;
}
