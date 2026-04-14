export type InspectionItemStatus = 'GREEN' | 'ORANGE' | 'RED';

export type InspectionItemCategory =
  'TIRES' | 'BRAKES' | 'LIGHTING' | 'BODYWORK' | 'FLUIDS' | 'SUSPENSION' | 'WINDSHIELD' | 'BATTERY' | 'OTHER';

export const INSPECTION_CATEGORIES: { value: InspectionItemCategory; label: string }[] = [
  { value: 'TIRES',      label: 'Pneumatiques' },
  { value: 'BRAKES',     label: 'Freinage' },
  { value: 'LIGHTING',   label: 'Éclairage' },
  { value: 'BODYWORK',   label: 'Carrosserie' },
  { value: 'FLUIDS',     label: 'Niveaux' },
  { value: 'SUSPENSION', label: 'Suspension' },
  { value: 'WINDSHIELD', label: 'Vitrage' },
  { value: 'BATTERY',    label: 'Batterie' },
  { value: 'OTHER',      label: 'Autre' },
];

export interface CatalogItemRef {
  id: string;
  name: string;
}

export interface InspectionReportItem {
  id?: string;
  category: InspectionItemCategory;
  label: string;
  status: InspectionItemStatus;
  notes?: string;
  photoUrl?: string;
  includeInQuote: boolean;
  sortOrder: number;
  /** Multiple catalog items linked for quote pre-fill */
  catalogItems?: CatalogItemRef[];
  createdAt?: string;
}

export interface InspectionReport {
  id: string;
  repairOrderId: string;
  repairOrderNumber: string;
  clientFullName?: string;
  vehicleInfo?: string;
  notes?: string;
  sentAt?: string;
  items: InspectionReportItem[];
  createdAt: string;
  /** Only present in response from generate-quote */
  createdQuoteId?: string;
}

export interface InspectionReportRequest {
  notes?: string;
  items: InspectionReportItemRequest[];
}

export interface InspectionReportItemRequest {
  category: InspectionItemCategory;
  label: string;
  status: InspectionItemStatus;
  notes?: string;
  photoUrl?: string;
  includeInQuote: boolean;
  sortOrder: number;
  catalogItemIds: string[];
}
