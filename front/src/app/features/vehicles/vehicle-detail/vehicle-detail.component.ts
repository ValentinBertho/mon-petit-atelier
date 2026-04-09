import { Component, OnInit, inject } from '@angular/core';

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

import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { VehicleService } from '../../../core/services/vehicle.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Vehicle } from '../../../core/models/vehicle.model';
import { RepairOrder } from '../../../core/models/repair-order.model';

import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';

@Component({
  selector: 'app-vehicle-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, InternalNotesComponent, BreadcrumbComponent],
  templateUrl: './vehicle-detail.component.html',
  styleUrls: ['./vehicle-detail.component.scss']
})
export class VehicleDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private vehicleService = inject(VehicleService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);

  vehicle: Vehicle | null = null;
  repairOrders: RepairOrder[] = [];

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

  private garageId = '';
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
        this.vehicleService.getVehicleHistory(this.garageId, this.vehicleId).subscribe({ next: (h) => this.history = h });
      },
      error: (err) => {
        console.error('Error loading repair orders:', err);
        this.loadingHistory = false;
      }
    });
  }

  archiveVehicle(): void {
    if (!this.vehicle) return;
    const vehicleInfo = `${this.vehicle.brand} ${this.vehicle.model} (${this.vehicle.registrationNumber})`;
    if (!confirm(`Archiver le véhicule "${vehicleInfo}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    this.vehicleService.archiveVehicle(this.garageId, this.vehicleId).subscribe({
      next: () => {
        this.router.navigate(['/vehicles']);
      },
      error: () => {
        this.error = 'Impossible d\'archiver ce véhicule.';
      }
    });
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: 'long',
      year: 'numeric'
    });
  }

  formatShortDate(dateStr: string): string {
    if (!dateStr) return '-';
    return new Date(dateStr).toLocaleDateString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric'
    });
  }

  get timeline(): TimelineEvent[] {
    const events: TimelineEvent[] = [];

    for (const ro of this.repairOrders) {
      events.push({
        type: 'repair',
        date: ro.createdAt,
        title: `OR ${ro.orderNumber}`,
        subtitle: ro.description || '',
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

  isOverdue(dateStr: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date();
  }

  getStatusClass(status: string): string {
    const statusMap: { [key: string]: string } = {
      'DRAFT': 'status-draft',
      'IN_PROGRESS': 'status-in-progress',
      'COMPLETED': 'status-completed',
      'CANCELLED': 'status-cancelled'
    };
    return statusMap[status] || 'status-default';
  }

  getStatusLabel(status: string): string {
    const statusLabels: { [key: string]: string } = {
      'DRAFT': 'Brouillon',
      'PENDING': 'En attente',
      'IN_PROGRESS': 'En cours',
      'WAITING_PARTS': 'Attente pièces',
      'COMPLETED': 'Terminé',
      'INVOICED': 'Facturé',
      'CANCELLED': 'Annulé'
    };
    return statusLabels[status] || status;
  }
}
