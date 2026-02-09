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
  linkedRepairOrderId: string;
  linkedRepairOrderNumber: string;
  createdAt: string;
}

export interface AppointmentRequest {
  startTime: string;
  serviceId: string;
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

export interface Availability {
  id: string;
  dayOfWeek: string;
  startTime: string;
  endTime: string;
  slotDurationMinutes: number;
  active: boolean;
}

export interface ClosureDay {
  id: string;
  closureDate: string;
  reason: string;
}
