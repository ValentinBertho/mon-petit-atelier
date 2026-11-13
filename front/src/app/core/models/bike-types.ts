/** Types de vélo (enum BikeType côté serveur). Facultatif, sur les vélos seulement. */
export interface BikeTypeOption {
  code: string;
  label: string;
}

export const BIKE_TYPES: BikeTypeOption[] = [
  { code: 'ROAD', label: 'Vélo de route' },
  { code: 'MOUNTAIN', label: 'VTT' },
  { code: 'CITY', label: 'Vélo de ville' },
  { code: 'ELECTRIC', label: 'Vélo électrique' },
  { code: 'CARGO', label: 'Vélo cargo' },
  { code: 'OTHER', label: 'Autre' },
];

export function bikeTypeLabel(code: string | null | undefined): string {
  return BIKE_TYPES.find(t => t.code === code)?.label ?? '';
}

/** Une auto se reconnaît à sa plaque, un vélo à sa marque ou à son numéro de série. */
export function vehicleIdentifier(v: { vehicleType?: string; registrationNumber?: string; serialNumber?: string } | null | undefined): string {
  if (!v) return '';
  return (v.vehicleType === 'CYCLE' ? v.serialNumber : v.registrationNumber) || '';
}

/** Validateur de groupe d'un nouveau vélo saisi en ligne : marque ou numéro de série. */
export function bikeIdentificationValidator(group: { get(name: string): { value: any } | null }): { [key: string]: boolean } | null {
  const brand = (group.get('brand')?.value || '').toString().trim();
  const serial = (group.get('serialNumber')?.value || '').toString().trim();
  return brand || serial ? null : { bikeIdentification: true };
}

/**
 * Corps d'un véhicule créé depuis un formulaire en ligne (devis, OR, RDV, fiche client) :
 * un vélo n'envoie ni plaque ni carburant, un type de vélo vide part en null.
 */
export function newVehiclePayload(value: any, isBike: boolean): any {
  if (isBike) {
    return { ...value, vehicleType: 'CYCLE', registrationNumber: '', fuelType: '', bikeType: value.bikeType || null };
  }
  return { ...value, bikeType: null, serialNumber: '' };
}
