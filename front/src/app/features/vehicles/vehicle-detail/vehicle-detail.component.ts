import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { VehicleReceptionService } from '../../../core/services/vehicle-reception.service';
import { AuthService } from '../../../core/services/auth.service';
import { Vehicle } from '../../../core/models/vehicle.model';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';
import { KmGaugeComponent } from '../../../shared/illustrations/km-gauge.component';
import { avatarTone } from '../../../shared/utils/avatar-tone';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { VehicleHealthComponent } from '../vehicle-health/vehicle-health.component';
import { bikeTypeLabel } from '../../../core/models/bike-types';

interface TimelineEvent {
  type: 'repair' | 'appointment' | 'invoice';
  date: string;
  title: string;
  subtitle: string;
  status: string;
  link?: any[];
  amount?: number;
  meta?: string;
}

@Component({
  selector: 'app-vehicle-detail',
  standalone: true,
  imports: [
    CommonModule, RouterLink,
    InternalNotesComponent, BreadcrumbComponent,
    SpinnerComponent, CarSideComponent, KmGaugeComponent, VehicleHealthComponent,
  ],
  templateUrl: './vehicle-detail.component.html',
  styleUrls: ['./vehicle-detail.component.scss']
})
export class VehicleDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private vehicleService = inject(VehicleService);
  private repairOrderService = inject(RepairOrderService);
  private receptionService = inject(VehicleReceptionService);
  private authService = inject(AuthService);
  private confirmService = inject(ConfirmDialogService);

  vehicle: Vehicle | null = null;
  repairOrders: RepairOrder[] = [];
  receptions: any[] = [];
  loadingReceptions = false;

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Véhicules', link: '/vehicles' }];
    if (this.vehicle) {
      const label = [this.vehicle.brand, this.vehicle.model].filter(Boolean).join(' ') || this.vehicle.registrationNumber || 'Détail';
      items.push({ label });
    }
    return items;
  }

  history: any = { appointments: [], repairOrders: [], invoices: [] };
  loading = true;
  loadingHistory = false;
  error = '';

  garageId = '';
  private vehicleId = '';

  ngOnInit(): void {
    this.vehicleId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';

    if (!this.vehicleId || !this.garageId) {
      this.error = 'Véhicule introuvable.';
      this.loading = false;
      return;
    }

    this.loadVehicle();
  }

  private loadVehicle(): void {
    this.loading = true;
    this.error = '';

    this.vehicleService.getVehicle(this.garageId, this.vehicleId).subscribe({
      next: (vehicle) => {
        this.vehicle = vehicle;
        this.loading = false;
        this.loadHistory();
      },
      error: () => {
        this.error = 'Impossible de charger les informations du véhicule.';
        this.loading = false;
      }
    });
  }

  private loadHistory(): void {
    this.loadingHistory = true;

    this.repairOrderService.getByVehicle(this.garageId, this.vehicleId).subscribe({
      next: (repairOrders) => {
        this.repairOrders = repairOrders.sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
        this.loadingHistory = false;
        this.vehicleService.getVehicleHistory(this.garageId, this.vehicleId).subscribe({
          next: (h) => this.history = h
        });
      },
      error: () => { this.loadingHistory = false; }
    });

    this.loadReceptions();
  }

  private loadReceptions(): void {
    this.loadingReceptions = true;
    this.receptionService.getByVehicle(this.garageId, this.vehicleId).subscribe({
      next: (list) => {
        this.receptions = (list || []).sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
        this.loadingReceptions = false;
      },
      error: () => { this.loadingReceptions = false; }
    });
  }

  formatReceptionDate(dateStr: string): string {
    if (!dateStr) return '';
    return new Date(dateStr).toLocaleString('fr-FR', {
      day: '2-digit', month: '2-digit', year: 'numeric',
      hour: '2-digit', minute: '2-digit'
    });
  }

  async archiveVehicle(): Promise<void> {
    if (!this.vehicle) return;
    const vehicleInfo = `${this.vehicle.brand} ${this.vehicle.model} (${this.vehicle.registrationNumber})`;
    if (!await this.confirmService.confirm(`Archiver le véhicule "${vehicleInfo}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    this.vehicleService.archiveVehicle(this.garageId, this.vehicleId).subscribe({
      next: () => this.router.navigate(['/vehicles']),
      error: () => { this.error = 'Impossible d\'archiver ce véhicule.'; }
    });
  }

  // ── Display helpers ───────────────────────────────────────────────────────

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit', month: 'long', year: 'numeric'
    });
  }

  formatShortDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit', month: '2-digit', year: 'numeric'
    });
  }

  isOverdue(dateStr: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date();
  }

  /** "FR · Diesel · 2021" */
  get isBike(): boolean {
    return this.vehicle?.vehicleType === 'CYCLE';
  }

  bikeTypeLabel = bikeTypeLabel;

  getVehicleEyebrow(): string {
    const parts: string[] = [];
    if (this.isBike) {
      const type = bikeTypeLabel(this.vehicle?.bikeType);
      if (type) parts.push(type);
      if (this.vehicle?.year) parts.push(String(this.vehicle.year));
      return parts.join(' · ');
    }
    if (this.vehicle?.registrationNumber) parts.push('FR');
    if (this.vehicle?.fuelType) parts.push(this.vehicle.fuelType);
    if (this.vehicle?.year) parts.push(String(this.vehicle.year));
    return parts.join(' · ');
  }

  /** e.g. "GT Line — 1.5 BlueHDi" from notes or empty */
  getVehicleVariant(): string {
    return '';
  }

  /** Mileage pct: 200 000 km = 100% */
  getMileagePct(): number {
    const km = this.vehicle?.mileage || 0;
    return Math.min(1, km / 200000);
  }

  /** Car color: neutral blue-grey (no color data in model) */
  getCarColor(): string {
    return '#3D5167';
  }

  getOwnerInitials(): string {
    const name = this.vehicle?.clientFullName?.trim() || '';
    const parts = name.split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.substring(0, 2).toUpperCase() || '?';
  }

  getOwnerToneClass(): string {
    const seed = this.vehicle?.clientId || this.vehicle?.clientFullName || '';
    return `avatar-${avatarTone(seed)}`;
  }

  getStatusLabel(status: string): string {
    const map: Record<string, string> = {
      DRAFT: 'Brouillon',
      PENDING: 'En attente',
      IN_PROGRESS: 'En cours',
      WAITING_PARTS: 'Attente pièces',
      COMPLETED: 'Terminé',
      INVOICED: 'Facturé',
      CANCELLED: 'Annulé',
      CONFIRMED: 'Confirmé',
    };
    return map[status] || status;
  }

  get timeline(): TimelineEvent[] {
    const events: TimelineEvent[] = [];

    for (const ro of this.repairOrders) {
      events.push({
        type: 'repair',
        date: ro.createdAt,
        title: ro.description || `OR ${ro.orderNumber}`,
        subtitle: ro.status,
        status: ro.status,
        link: ['/repair-orders', ro.id],
        amount: ro.totalAmount,
        meta: ro.mileageAtEntry ? `${ro.mileageAtEntry.toLocaleString('fr-FR')} km` : undefined
      });
    }

    for (const appt of (this.history.appointments || [])) {
      events.push({
        type: 'appointment',
        date: appt.date || appt.startTime,
        title: appt.service || 'Rendez-vous',
        subtitle: appt.status || '',
        status: appt.status
      });
    }

    for (const inv of (this.history.invoices || [])) {
      events.push({
        type: 'invoice',
        date: inv.createdAt || inv.date,
        title: `Facture ${inv.invoiceNumber}`,
        subtitle: inv.status || '',
        status: inv.status,
        amount: inv.totalTtc
      });
    }

    return events.sort((a, b) => new Date(b.date).getTime() - new Date(a.date).getTime());
  }

  /** Sum of amounts from last 12 months for the logbook header */
  get timelineTotal(): number {
    const cutoff = new Date();
    cutoff.setFullYear(cutoff.getFullYear() - 1);
    return this.timeline
      .filter(e => new Date(e.date) >= cutoff && e.amount != null)
      .reduce((sum, e) => sum + (e.amount || 0), 0);
  }

  getStatusClass(status: string): string {
    const map: Record<string, string> = {
      DRAFT: 'status-draft',
      IN_PROGRESS: 'status-in-progress',
      COMPLETED: 'status-completed',
      CANCELLED: 'status-cancelled'
    };
    return map[status] || 'status-default';
  }
}
