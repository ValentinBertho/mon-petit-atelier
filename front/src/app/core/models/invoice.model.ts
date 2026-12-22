import { EmailDelivery } from './email-delivery.model';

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
  /** Détail des encaissements — une facture peut être réglée en plusieurs fois. */
  payments?: InvoicePayment[];
  /** Reste à payer calculé côté serveur (TTC − somme des règlements). */
  remainingAmount?: number;
  lines: InvoiceLine[];
  createdAt: string;
  /** Présent seulement en réponse à un envoi. */
  emailDelivery?: EmailDelivery;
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
  /** Rendez-vous terminé réglé par cette facture, sans OR. */
  appointmentId?: string;
  dueDate?: string;
  operationCategory?: 'GOODS' | 'SERVICES' | 'MIXED';
  notes?: string;
  lines?: InvoiceLineRequest[];
}

export interface InvoiceLineRequest {
  description: string;
  quantity: number;
  unitPriceHt: number;
  tvaRate: number;
  lineType?: string;
}

export interface CreditNoteRequest {
  mode: 'FULL' | 'PARTIAL' | 'FREE';
  notes?: string;
  freeDescription?: string;
  freeAmountHt?: number;
  freeTvaRate?: number;
  lines?: CreditNoteLineRequest[];
}

export interface CreditNoteLineRequest {
  originalLineId: string;
  quantity?: number;
}

export interface InvoicePayment {
  id: string;
  amount: number;
  paymentDate: string;
  paymentMethod?: string;
  /** Motif, sur la ligne qui annule un règlement. */
  note?: string;
  reversal?: boolean;
  cancelled?: boolean;
}
