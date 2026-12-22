/** Relecture d'un fichier de clients (POST /client-imports/preview). */
export interface ClientImportPreview {
  sheetName: string | null;
  rowCount: number;
  columns: ClientImportColumn[];
  /** Faux tant qu'aucune colonne ne donne le nom du client. */
  ready: boolean;
  newClients: number;
  newVehicles: number;
  knownClients: number;
  knownVehicles: number;
  motReminders: number;
  examples: { name: string; phone: string | null; email: string | null; address: string | null; vehicles: string[] }[];
  skippedRows: number;
  warnings: number;
  notices: { line: number; name: string | null; message: string; skipped: boolean }[];
}

export interface ClientImportColumn {
  /** Rang de la colonne dans le fichier. */
  index: number;
  title: string;
  example: string;
  /** Code `ImportField` de l'API, ou null si la colonne n'est pas reprise. */
  field: string | null;
}

export interface ClientImport {
  id: string;
  createdAt: string;
  clientsCreated: number;
  vehiclesCreated: number;
  cancelledAt: string | null;
}

export interface ClientImportCancellation {
  clientsRemoved: number;
  vehiclesRemoved: number;
  clientsKept: number;
  vehiclesKept: number;
}

interface FieldChoice {
  value: string;
  label: string;
}

const CLIENT_FIELDS: FieldChoice[] = [
  { value: 'FULL_NAME', label: 'Nom et prénom' },
  { value: 'LAST_NAME', label: 'Nom' },
  { value: 'FIRST_NAME', label: 'Prénom' },
  { value: 'CIVILITY', label: 'Civilité' },
  { value: 'COMPANY', label: 'Société' },
  { value: 'PHONE', label: 'Téléphone' },
  { value: 'EMAIL', label: 'E-mail' },
  { value: 'ADDRESS', label: 'Adresse' },
  { value: 'ZIP', label: 'Code postal' },
  { value: 'CITY', label: 'Ville' },
  { value: 'NOTES', label: 'Notes internes' },
];

const PLATE: FieldChoice = { value: 'PLATE', label: 'Immatriculation' };
const SERIAL: FieldChoice = { value: 'SERIAL', label: 'N° de série du vélo' };
const SHARED_VEHICLE_FIELDS: FieldChoice[] = [
  { value: 'VEHICLE', label: 'Marque et modèle' },
  { value: 'BRAND', label: 'Marque' },
  { value: 'MODEL', label: 'Modèle' },
  { value: 'YEAR', label: 'Année ou mise en circulation' },
];
const CAR_FIELDS: FieldChoice[] = [
  { value: 'MILEAGE', label: 'Kilométrage' },
  { value: 'FUEL', label: 'Carburant' },
  { value: 'VIN', label: 'N° de châssis (VIN)' },
  { value: 'MOT_DATE', label: 'Prochain contrôle technique' },
];

/** Choix proposés pour une colonne. Un atelier vélo ne voit ni plaque ni contrôle technique. */
export function importFieldGroups(garageType: string | null | undefined): { label: string; fields: FieldChoice[] }[] {
  const vehicle = garageType === 'CYCLE'
    ? [SERIAL, ...SHARED_VEHICLE_FIELDS]
    : [PLATE, ...(garageType === 'MULTI' ? [SERIAL] : []), ...SHARED_VEHICLE_FIELDS, ...CAR_FIELDS];
  return [
    { label: 'Client', fields: CLIENT_FIELDS },
    { label: garageType === 'CYCLE' ? 'Vélo' : 'Véhicule', fields: vehicle },
  ];
}

/** Contenu de chaque colonne tel que l'API l'attend : « LAST_NAME,,PHONE » ignore la deuxième. */
export function columnsToFields(columns: ClientImportColumn[]): string {
  const fields: string[] = [];
  columns.forEach(c => fields[c.index] = c.field ?? '');
  return Array.from(fields, f => f ?? '').join(',');
}

/** « 1 client et 2 véhicules », ou un seul des deux s'il n'y a que lui. */
export function countLabel(clients: number, vehicles: number, bike: boolean): string {
  const plural = (n: number, word: string) => `${n.toLocaleString('fr-FR')} ${word}${n > 1 ? 's' : ''}`;
  const parts = [
    clients > 0 ? plural(clients, 'client') : '',
    vehicles > 0 ? plural(vehicles, bike ? 'vélo' : 'véhicule') : '',
  ].filter(Boolean);
  return parts.join(' et ') || 'Rien';
}
