/**
 * Prestations proposées à l'assistant de démarrage, selon l'activité de l'atelier.
 * Prix et durées indicatifs : l'atelier les ajuste ensuite dans ses paramètres.
 */
export interface ServicePresetDefinition {
  name: string;
  description: string;
  durationMinutes: number;
  estimatedPrice: number;
  /** Code `ServiceCategory` de l'API. */
  category: string;
  /** Cochée d'avance : les prestations que presque tous les ateliers proposent. */
  preselected?: boolean;
}

const AUTO_PRESETS: ServicePresetDefinition[] = [
  { name: 'Vidange + filtre à huile', description: 'Vidange moteur et remplacement filtre à huile', durationMinutes: 60, estimatedPrice: 89, category: 'SERVICING', preselected: true },
  { name: 'Révision complète', description: 'Contrôle et remplacement des consommables', durationMinutes: 90, estimatedPrice: 149, category: 'SERVICING', preselected: true },
  { name: 'Freins (disques + plaquettes)', description: 'Remplacement disques et plaquettes d\'un essieu', durationMinutes: 90, estimatedPrice: 180, category: 'BRAKES', preselected: true },
  { name: 'Changement pneumatiques', description: 'Montage et équilibrage 4 pneus', durationMinutes: 60, estimatedPrice: 60, category: 'TYRES_WHEELS', preselected: true },
  { name: 'Diagnostic électronique', description: 'Lecture et analyse des codes défauts', durationMinutes: 30, estimatedPrice: 55, category: 'DIAGNOSTICS' },
  { name: 'Contrôle pré-CT', description: 'Vérification complète avant contrôle technique', durationMinutes: 60, estimatedPrice: 75, category: 'MOT_PREPARATION' },
  { name: 'Distribution / courroie', description: 'Remplacement courroie de distribution', durationMinutes: 180, estimatedPrice: 350, category: 'TIMING_BELT' },
  { name: 'Climatisation (recharge)', description: 'Recharge gaz et contrôle circuit clim', durationMinutes: 60, estimatedPrice: 95, category: 'AIR_CONDITIONING' },
];

const BIKE_PRESETS: ServicePresetDefinition[] = [
  { name: 'Révision vélo', description: 'Réglage freins et vitesses, serrages, graissage, contrôle complet', durationMinutes: 60, estimatedPrice: 65, category: 'SERVICING', preselected: true },
  { name: 'Révision vélo électrique', description: 'Révision complète et diagnostic batterie et moteur', durationMinutes: 90, estimatedPrice: 95, category: 'SERVICING', preselected: true },
  { name: 'Réparation crevaison', description: 'Démontage, réparation ou remplacement de la chambre à air', durationMinutes: 20, estimatedPrice: 15, category: 'TYRES_WHEELS', preselected: true },
  { name: 'Réglage des freins', description: 'Réglage et contrôle des patins ou plaquettes', durationMinutes: 20, estimatedPrice: 15, category: 'BRAKES', preselected: true },
  { name: 'Changement de plaquettes ou patins', description: 'Remplacement sur une roue, pièces en sus', durationMinutes: 30, estimatedPrice: 20, category: 'BRAKES' },
  { name: 'Réglage des vitesses', description: 'Réglage des dérailleurs avant et arrière', durationMinutes: 20, estimatedPrice: 15, category: 'DRIVETRAIN' },
  { name: 'Changement de chaîne', description: 'Contrôle d\'usure et remplacement de la chaîne, pièce en sus', durationMinutes: 20, estimatedPrice: 15, category: 'DRIVETRAIN' },
  { name: 'Dévoilage de roue', description: 'Dévoilage et tension des rayons', durationMinutes: 30, estimatedPrice: 20, category: 'TYRES_WHEELS' },
];

/**
 * Taux horaire de main d'œuvre proposé à l'assistant (HT), ajouté au catalogue pour les devis.
 * Indicatif : l'atelier le corrige avant de valider.
 */
export function defaultLaborRateFor(garageType: string | null | undefined): number {
  return garageType === 'CYCLE' ? 45 : 60;
}

export function servicePresetsFor(garageType: string | null | undefined): ServicePresetDefinition[] {
  if (garageType === 'CYCLE') return BIKE_PRESETS.map(p => ({ ...p }));
  if (garageType === 'MULTI') return [...AUTO_PRESETS, ...BIKE_PRESETS].map(p => ({ ...p }));
  return AUTO_PRESETS.map(p => ({ ...p }));
}
