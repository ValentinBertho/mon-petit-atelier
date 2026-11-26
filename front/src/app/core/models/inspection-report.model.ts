/** UNCHECKED : point pas encore vérifié, le rapport ne part pas chez le client tant qu'il en reste. */
export type InspectionItemStatus = 'UNCHECKED' | 'GREEN' | 'ORANGE' | 'RED';

export type InspectionItemCategory =
  'TIRES' | 'BRAKES' | 'LIGHTING' | 'BODYWORK' | 'FLUIDS' | 'SUSPENSION' | 'WINDSHIELD' | 'BATTERY'
  | 'DRIVETRAIN' | 'WHEELS' | 'FRAME' | 'OTHER';

export const INSPECTION_CATEGORIES: { value: InspectionItemCategory; label: string }[] = [
  { value: 'TIRES',      label: 'Pneumatiques' },
  { value: 'BRAKES',     label: 'Freinage' },
  { value: 'LIGHTING',   label: 'Éclairage' },
  { value: 'BODYWORK',   label: 'Carrosserie' },
  { value: 'FLUIDS',     label: 'Niveaux' },
  { value: 'SUSPENSION', label: 'Suspension' },
  { value: 'WINDSHIELD', label: 'Vitrage' },
  { value: 'BATTERY',    label: 'Batterie' },
  { value: 'DRIVETRAIN', label: 'Transmission' },
  { value: 'WHEELS',     label: 'Roues' },
  { value: 'FRAME',      label: 'Cadre et direction' },
  { value: 'OTHER',      label: 'Autre' },
];

const AUTO_CATEGORIES: InspectionItemCategory[] =
  ['TIRES', 'BRAKES', 'LIGHTING', 'BODYWORK', 'FLUIDS', 'SUSPENSION', 'WINDSHIELD', 'BATTERY', 'OTHER'];
const BIKE_CATEGORIES: InspectionItemCategory[] =
  ['TIRES', 'WHEELS', 'BRAKES', 'DRIVETRAIN', 'FRAME', 'SUSPENSION', 'LIGHTING', 'BATTERY', 'OTHER'];

/** Les catégories proposées à la saisie : un vélo n'a ni vitrage ni niveaux, une auto pas de dérailleur. */
export function inspectionCategoriesFor(isBike: boolean): { value: InspectionItemCategory; label: string }[] {
  const wanted = isBike ? BIKE_CATEGORIES : AUTO_CATEGORIES;
  return wanted.map(value => INSPECTION_CATEGORIES.find(c => c.value === value)!);
}

const AUTO_DEFAULT_ITEMS: { category: InspectionItemCategory; label: string }[] = [
  { category: 'TIRES',      label: 'Pneumatique avant gauche' },
  { category: 'TIRES',      label: 'Pneumatique avant droit' },
  { category: 'TIRES',      label: 'Pneumatique arrière gauche' },
  { category: 'TIRES',      label: 'Pneumatique arrière droit' },
  { category: 'BRAKES',     label: 'Freins avant' },
  { category: 'BRAKES',     label: 'Freins arrière' },
  { category: 'LIGHTING',   label: 'Feux avant' },
  { category: 'LIGHTING',   label: 'Feux arrière' },
  { category: 'BODYWORK',   label: 'Carrosserie générale' },
  { category: 'FLUIDS',     label: 'Niveau huile moteur' },
  { category: 'FLUIDS',     label: 'Liquide de frein' },
  { category: 'FLUIDS',     label: 'Liquide de refroidissement' },
  { category: 'SUSPENSION', label: 'Amortisseurs avant' },
  { category: 'SUSPENSION', label: 'Amortisseurs arrière' },
  { category: 'WINDSHIELD', label: 'Pare-brise' },
  { category: 'BATTERY',    label: 'Batterie' },
];

const BIKE_DEFAULT_ITEMS: { category: InspectionItemCategory; label: string }[] = [
  { category: 'TIRES',      label: 'Pneu avant' },
  { category: 'TIRES',      label: 'Pneu arrière' },
  { category: 'WHEELS',     label: 'Roue avant (voile, rayons, moyeu)' },
  { category: 'WHEELS',     label: 'Roue arrière (voile, rayons, moyeu)' },
  { category: 'BRAKES',     label: 'Frein avant (patins ou plaquettes)' },
  { category: 'BRAKES',     label: 'Frein arrière (patins ou plaquettes)' },
  { category: 'DRIVETRAIN', label: 'Chaîne (usure)' },
  { category: 'DRIVETRAIN', label: 'Cassette et plateaux' },
  { category: 'DRIVETRAIN', label: 'Dérailleurs et passage des vitesses' },
  { category: 'DRIVETRAIN', label: 'Câbles et gaines' },
  { category: 'FRAME',      label: 'Cadre et fourche' },
  { category: 'FRAME',      label: 'Jeu de direction' },
  { category: 'FRAME',      label: 'Boîtier de pédalier et pédales' },
  { category: 'LIGHTING',   label: 'Éclairage et catadioptres' },
  { category: 'BATTERY',    label: 'Batterie et moteur (vélo électrique)' },
];

/**
 * Les points d'inspection par défaut, quand l'atelier n'a pas défini son propre modèle.
 * `electric = false` retire la batterie d'un vélo musculaire ; inconnu, on la garde.
 */
export function defaultInspectionItems(isBike: boolean, electric?: boolean): { category: InspectionItemCategory; label: string }[] {
  if (!isBike) return AUTO_DEFAULT_ITEMS.map(d => ({ ...d }));
  return BIKE_DEFAULT_ITEMS
    .filter(d => d.category !== 'BATTERY' || electric !== false)
    .map(d => ({ ...d }));
}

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
