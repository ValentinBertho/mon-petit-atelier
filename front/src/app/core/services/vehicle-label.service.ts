import { Injectable } from '@angular/core';

export type VehicleType = 'AUTO' | 'CYCLE';
export type GarageType = 'AUTO' | 'CYCLE' | 'MULTI';

export interface VehicleLabels {
  singular: string;
  plural: string;
  registration: string;
  registrationPlaceholder: string;
  brandLabel: string;
  modelLabel: string;
  yearLabel: string;
  icon: string;
}

@Injectable({
  providedIn: 'root'
})
export class VehicleLabelService {

  private readonly labels: Record<VehicleType, VehicleLabels> = {
    AUTO: {
      singular: 'Véhicule',
      plural: 'Véhicules',
      registration: 'Immatriculation',
      registrationPlaceholder: 'AB-123-CD',
      brandLabel: 'Marque',
      modelLabel: 'Modèle',
      yearLabel: 'Année',
      icon: 'M5 17h14M5 17a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1l2-3h8l2 3h1a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2M5 17a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm14 0a2 2 0 1 0 0 4 2 2 0 0 0 0-4z'
    },
    CYCLE: {
      singular: 'Cycle',
      plural: 'Cycles',
      registration: 'Numéro de série',
      registrationPlaceholder: 'WTU123456789',
      brandLabel: 'Marque',
      modelLabel: 'Modèle',
      yearLabel: 'Année',
      icon: 'M12 3v3m-6.8 1.6L2 5l1.6 3.2M18.8 7.6L22 5l-1.6 3.2M5 14a7 7 0 1 0 14 0 7 7 0 0 0-14 0zm7-3v3l2 2'
    }
  };

  /**
   * Get labels for a specific vehicle type
   */
  getLabels(type: VehicleType = 'AUTO'): VehicleLabels {
    return this.labels[type] || this.labels.AUTO;
  }

  /**
   * Get labels based on garage type
   * If garage is MULTI, defaults to AUTO
   */
  getLabelsForGarage(garageType: GarageType = 'AUTO'): VehicleLabels {
    if (garageType === 'CYCLE') {
      return this.labels.CYCLE;
    }
    return this.labels.AUTO;
  }

  /**
   * Get singular label (ex: "Véhicule" or "Cycle")
   */
  getSingular(type: VehicleType = 'AUTO'): string {
    return this.getLabels(type).singular;
  }

  /**
   * Get plural label (ex: "Véhicules" or "Cycles")
   */
  getPlural(type: VehicleType = 'AUTO'): string {
    return this.getLabels(type).plural;
  }

  /**
   * Get registration label (ex: "Immatriculation" or "Numéro de série")
   */
  getRegistrationLabel(type: VehicleType = 'AUTO'): string {
    return this.getLabels(type).registration;
  }

  /**
   * Get registration placeholder
   */
  getRegistrationPlaceholder(type: VehicleType = 'AUTO'): string {
    return this.getLabels(type).registrationPlaceholder;
  }

  /**
   * Get icon SVG path for vehicle type
   */
  getIcon(type: VehicleType = 'AUTO'): string {
    return this.getLabels(type).icon;
  }

  /**
   * Get garage type label
   */
  getGarageTypeLabel(garageType: GarageType): string {
    const labels: Record<GarageType, string> = {
      AUTO: 'Garage Automobile',
      CYCLE: 'Atelier Cycle',
      MULTI: 'Garage Multi-services'
    };
    return labels[garageType] || 'Garage';
  }

  /**
   * Get garage icon SVG path
   */
  getGarageIcon(garageType: GarageType): string {
    const icons: Record<GarageType, string> = {
      AUTO: 'M5 17h14M5 17a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1l2-3h8l2 3h1a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2M5 17a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm14 0a2 2 0 1 0 0 4 2 2 0 0 0 0-4z',
      CYCLE: 'M12 3v3m-6.8 1.6L2 5l1.6 3.2M18.8 7.6L22 5l-1.6 3.2M5 14a7 7 0 1 0 14 0 7 7 0 0 0-14 0zm7-3v3l2 2',
      MULTI: 'M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z'
    };
    return icons[garageType] || icons.AUTO;
  }
}
