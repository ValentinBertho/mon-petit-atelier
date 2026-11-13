export interface RepairOrder {
  id: string;
  orderNumber: string;
  status: string;
  description: string;
  notes: string;
  laborHours: number;
  hourlyRate: number;
  totalParts: number;
  totalLabor: number;
  totalAmount: number;
  clientSignatureUrl?: string;
  mileageAtEntry?: number;
  mileageAtExit?: number;
  awaitedPart?: string;
  partSupplier?: string;
  partExpectedDate?: string;
  nextMotDate?: string;
  nextServiceDate?: string;
  clientFullName: string;
  clientId: string;
  vehicleInfo: string;
  vehicleType?: string;
  bikeType?: string;
  vehicleId: string;
  mechanicFullName: string;
  mechanicId?: string;
  appointmentId: string;
  linkedQuoteNumber: string;
  linkedQuoteId: string;
  linkedQuoteStatus?: string;
  linkedInvoiceNumber: string;
  linkedInvoiceId: string;
  lines: RepairOrderLine[];
  createdAt: string;
}

export interface RepairOrderLine {
  id: string;
  description: string;
  quantity: number;
  unitPrice: number;
  tvaRate: number;
  totalHt: number;
  totalTtc: number;
  totalPrice: number;
  lineType: string;
}

export interface RepairOrderRequest {
  description?: string;
  notes?: string;
  clientId: string;
  vehicleId: string;
  mechanicId?: string;
  appointmentId?: string;
  laborHours?: number;
  hourlyRate?: number;
  mileageAtEntry?: number;
  mileageAtExit?: number;
  nextMotDate?: string;
  nextServiceDate?: string;
  lines?: RepairOrderLineRequest[];
}

export interface RepairOrderLineRequest {
  description: string;
  quantity: number;
  unitPrice: number;
  tvaRate: number;
  lineType: string;
}
