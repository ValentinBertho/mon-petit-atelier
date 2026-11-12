/**
 * Catégories communes de prestations (enum ServiceCategory côté API). Facultatives : elles
 * préparent la recherche d'ateliers par prestation, le nom de chaque prestation reste libre.
 */
export interface ServiceCategoryOption {
  code: string;
  label: string;
  /** Types d'atelier concernés (AUTO, MOTO, CYCLE). Un atelier MULTI voit toutes les catégories. */
  garageTypes: string[];
}

export const SERVICE_CATEGORIES: ServiceCategoryOption[] = [
  { code: 'SERVICING', label: 'Vidange et révision', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'BRAKES', label: 'Freinage', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'TYRES_WHEELS', label: 'Pneus et roues', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'TIMING_BELT', label: 'Distribution', garageTypes: ['AUTO', 'MOTO'] },
  { code: 'CLUTCH_GEARBOX', label: 'Embrayage et boîte', garageTypes: ['AUTO', 'MOTO'] },
  { code: 'DRIVETRAIN', label: 'Transmission (chaîne, dérailleur)', garageTypes: ['MOTO', 'CYCLE'] },
  { code: 'AIR_CONDITIONING', label: 'Climatisation', garageTypes: ['AUTO'] },
  { code: 'DIAGNOSTICS', label: 'Diagnostic électronique', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'BATTERY_ELECTRICAL', label: 'Batterie et électricité', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'SUSPENSION_STEERING', label: 'Suspension et direction', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
  { code: 'EXHAUST', label: 'Échappement', garageTypes: ['AUTO', 'MOTO'] },
  { code: 'BODYWORK', label: 'Carrosserie', garageTypes: ['AUTO', 'MOTO'] },
  { code: 'GLAZING', label: 'Vitrage', garageTypes: ['AUTO'] },
  { code: 'MOT_PREPARATION', label: 'Préparation au contrôle technique', garageTypes: ['AUTO', 'MOTO'] },
  { code: 'OTHER', label: 'Autre', garageTypes: ['AUTO', 'MOTO', 'CYCLE'] },
];

export function serviceCategoriesFor(garageType: string | null | undefined): ServiceCategoryOption[] {
  if (!garageType || garageType === 'MULTI') {
    return SERVICE_CATEGORIES;
  }
  return SERVICE_CATEGORIES.filter(c => c.garageTypes.includes(garageType));
}

export function serviceCategoryLabel(code: string | null | undefined): string {
  return SERVICE_CATEGORIES.find(c => c.code === code)?.label ?? '';
}
