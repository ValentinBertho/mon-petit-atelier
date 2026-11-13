import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { MileageReading, VehicleHealth, VehicleHealthFinding } from '../../../core/models/vehicle.model';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

const CATEGORY_LABELS: Record<string, string> = {
  TIRES: 'Pneumatiques', BRAKES: 'Freinage', LIGHTING: 'Éclairage', BODYWORK: 'Carrosserie',
  FLUIDS: 'Niveaux', SUSPENSION: 'Suspension', WINDSHIELD: 'Vitrage', BATTERY: 'Batterie',
  DRIVETRAIN: 'Transmission', WHEELS: 'Roues', FRAME: 'Cadre et direction', OTHER: 'Divers',
};

const SOURCE_LABELS: Record<string, string> = {
  ENTRY: 'Entrée atelier', EXIT: 'Sortie atelier', RECEPTION: 'PV de réception',
};

/**
 * Carnet de santé du véhicule : les points relevés ORANGE ou ROUGE aux inspections et pas encore
 * traités, puis l'historique du kilométrage.
 */
@Component({
  selector: 'app-vehicle-health',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './vehicle-health.component.html',
  styleUrl: './vehicle-health.component.scss'
})
export class VehicleHealthComponent implements OnInit {
  @Input({ required: true }) garageId!: string;
  @Input({ required: true }) vehicleId!: string;
  /** Un vélo n'a pas de compteur : la partie kilométrage est masquée. */
  @Input() showMileage = true;

  private vehicleService = inject(VehicleService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  health: VehicleHealth | null = null;
  loading = true;
  showAllMileage = false;
  resolving: string | null = null;

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.loading = true;
    this.vehicleService.getVehicleHealth(this.garageId, this.vehicleId).subscribe({
      next: (h) => { this.health = h; this.loading = false; },
      error: () => {
        this.loading = false;
        this.toast.error('Impossible de charger le carnet de santé du véhicule');
      }
    });
  }

  /** Relevés du plus récent au plus ancien ; les cinq derniers par défaut. */
  get mileageRows(): MileageReading[] {
    const rows = [...(this.health?.mileageHistory || [])].reverse();
    return this.showAllMileage ? rows : rows.slice(0, 5);
  }

  categoryLabel(category: string): string {
    return CATEGORY_LABELS[category] || category;
  }

  sourceLabel(source: string): string {
    return SOURCE_LABELS[source] || source;
  }

  async resolve(finding: VehicleHealthFinding): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Marquer ce point comme traité ?',
      message: `« ${finding.label} » ne sera plus suivi ni rappelé au client. Une prochaine inspection pourra le signaler à nouveau.`,
      confirmLabel: 'Marquer traité',
    });
    if (!ok) return;
    this.resolving = finding.itemId;
    this.vehicleService.resolveHealthFinding(this.garageId, this.vehicleId, finding.itemId).subscribe({
      next: () => {
        this.resolving = null;
        if (this.health) {
          this.health.openFindings = this.health.openFindings.filter(f => f.itemId !== finding.itemId);
        }
        this.toast.success('Point marqué comme traité');
      },
      error: () => {
        this.resolving = null;
        this.toast.error('Impossible de mettre à jour ce point');
      }
    });
  }
}
