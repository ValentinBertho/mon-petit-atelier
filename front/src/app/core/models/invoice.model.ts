export interface Invoice {
  id: string;
  invoiceNumber: string;
  status: string;
  issueDate: string;
  dueDate: string;
  totalHt: number;
  totalTva: number;
  totalTtc: number;
  notes: string;
  clientFullName: string;
  clientId?: string;
  vehicleInfo: string;
  repairOrderId?: string;
  repairOrderNumber: string;
  quoteId?: string;
  quoteNumber: string;
  appointmentId?: string;
  paymentDate?: string;
  paymentMethod?: string;
  depositAmount?: number;
  lines: InvoiceLine[];
  createdAt: string;
  type?: string;
  creditNoteForInvoiceId?: string;
  creditNoteForInvoiceNumber?: string;
  creditNoteId?: string;
  creditNoteNumber?: string;
}

export interface InvoiceLine {
  id: string;
  description: string;
  quantity: number;
  unitPriceHt: number;
  tvaRate: number;
  totalHt: number;
  totalTtc: number;
}

export interface InvoiceRequest {
  clientId: string;
  vehicleId?: string;
  repairOrderId?: string;
  quoteId?: string;
  dueDate?: string;
  notes?: string;
  lines?: InvoiceLineRequest[];
}

export interface InvoiceLineRequest {
  description: string;
  quantity: number;
  unitPriceHt: number;
  tvaRate: number;
}
