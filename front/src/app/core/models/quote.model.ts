import { EmailDelivery } from './email-delivery.model';

export interface Quote {
  id: string;
  quoteNumber: string;
  status: string;
  validUntil: string;
  totalHt: number;
  totalTva: number;
  totalTtc: number;
  notes: string;
  clientSignatureUrl?: string;
  signedAt?: string;
  signatureIp?: string;
  repairOrderNumber: string;
  repairOrderId: string;
  complementary?: boolean;
  linesAddedToOrderAt?: string;
  requestedByClient?: boolean;
  clientRequestMessage?: string;
  refusalReason?: string;
  revisionOfId?: string;
  revisionOfNumber?: string;
  revisedById?: string;
  revisedByNumber?: string;
  linkedInvoiceNumber: string;
  linkedInvoiceId: string;
  appointmentId?: string;
  clientFullName: string;
  clientPhone?: string;
  clientEmail?: string;
  /** Présent seulement en réponse à un envoi. */
  emailDelivery?: EmailDelivery;
  clientId: string;
  vehicleInfo: string;
  vehicleId?: string;
  lines: QuoteLine[];
  createdAt: string;
}

export interface QuoteLine {
  id: string;
  description: string;
  quantity: number;
  unitPriceHt: number;
  tvaRate: number;
  totalHt: number;
  totalTtc: number;
  lineType?: string;
}

export interface QuoteRequest {
  clientId: string;
  vehicleId?: string;
  validUntil?: string;
  notes?: string;
  lines?: QuoteLineRequest[];
}

export interface QuoteLineRequest {
  description: string;
  quantity: number;
  unitPriceHt: number;
  tvaRate: number;
  lineType?: string;
}
