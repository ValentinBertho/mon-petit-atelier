import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { avatarTone } from '../../../shared/utils/avatar-tone';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { QuoteService } from '../../../core/services/quote.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { Quote } from '../../../core/models/quote.model';
import { Invoice } from '../../../core/models/invoice.model';

import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-client-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, InternalNotesComponent, BreadcrumbComponent, SpinnerComponent],
  templateUrl: './client-detail.component.html',
  styleUrl: './client-detail.component.scss'
})
export class ClientDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private repairOrderService = inject(RepairOrderService);
  private quoteService = inject(QuoteService);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  client: Client | null = null;
  vehicles: Vehicle[] = [];

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Clients', link: '/clients' }];
    if (this.client) items.push({ label: `${this.client.firstName} ${this.client.lastName}` });
    return items;
  }
  repairOrders: RepairOrder[] = [];
  quotes: Quote[] = [];
  invoices: Invoice[] = [];

  loading = true;
  loadingVehicles = false;
  loadingHistory = false;
  error = '';

  activeTab: 'vehicles' | 'repair-orders' | 'quotes' | 'invoices' = 'vehicles';

  private garageId = '';
  readonly isOwner = this.authService.isGarageOwner();
  private clientId = '';

  ngOnInit(): void {
    this.clientId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';

    if (!this.clientId || !this.garageId) {
      this.error = 'Client introuvable.';
      this.loading = false;
      return;
    }

    this.loadClient();
  }

  private loadClient(): void {
    this.loading = true;
    this.error = '';

    this.clientService.getClient(this.garageId, this.clientId).subscribe({
      next: (client) => {
        this.client = client;
        this.loading = false;
        this.loadVehicles();
      },
      error: () => {
        this.error = 'Impossible de charger les informations du client.';
        this.loading = false;
      }
    });
  }

  private loadVehicles(): void {
    this.loadingVehicles = true;
    this.vehicleService.getByClient(this.garageId, this.clientId).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
        this.loadingVehicles = false;
        this.loadHistory();
      },
      error: () => {
        this.loadingVehicles = false;
      }
    });
  }

  private loadHistory(): void {
    this.loadingHistory = true;

    this.repairOrderService.getByClient(this.garageId, this.clientId).subscribe({
      next: (repairOrders) => {
        this.repairOrders = repairOrders.sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
      },
      error: (err) => {
        console.error('Error loading repair orders:', err);
      }
    });

    this.quoteService.getByClient(this.garageId, this.clientId).subscribe({
      next: (quotes) => {
        this.quotes = quotes.sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
      },
      error: (err) => {
        console.error('Error loading quotes:', err);
      }
    });

    // Factures réservées au propriétaire : l'onglet est masqué pour un mécanicien.
    if (!this.isOwner) {
      this.loadingHistory = false;
      return;
    }
    this.invoiceService.getByClient(this.garageId, this.clientId).subscribe({
      next: (invoices) => {
        this.invoices = invoices.sort((a, b) =>
          new Date(b.issueDate).getTime() - new Date(a.issueDate).getTime()
        );
        this.loadingHistory = false;
      },
      error: (err) => {
        console.error('Error loading invoices:', err);
        this.loadingHistory = false;
      }
    });
  }

  setActiveTab(tab: 'vehicles' | 'repair-orders' | 'quotes' | 'invoices'): void {
    this.activeTab = tab;
  }

  getStatusClass(status: string): string {
    const statusMap: { [key: string]: string } = {
      'DRAFT': 'status-draft',
      'PENDING': 'status-pending',
      'SENT': 'status-sent',
      'ACCEPTED': 'status-accepted',
      'REJECTED': 'status-rejected',
      'IN_PROGRESS': 'status-in-progress',
      'COMPLETED': 'status-completed',
      'PAID': 'status-paid',
      'CANCELLED': 'status-cancelled',
      'OVERDUE': 'status-overdue'
    };
    return statusMap[status] || 'status-default';
  }

  getStatusLabel(status: string): string {
    const statusLabels: { [key: string]: string } = {
      'DRAFT': 'Brouillon',
      'PENDING': 'En attente',
      'SENT': 'Envoyé',
      'ACCEPTED': 'Accepté',
      'REJECTED': 'Refusé',
      'IN_PROGRESS': 'En cours',
      'COMPLETED': 'Terminé',
      'PAID': 'Payé',
      'CANCELLED': 'Annulé',
      'OVERDUE': 'En retard'
    };
    return statusLabels[status] || status;
  }

  async archiveClient(): Promise<void> {
    if (!this.client) return;
    const fullName = `${this.client.firstName} ${this.client.lastName}`;
    if (!await this.confirmService.confirm(`Archiver le client "${fullName}" ? Il sera masqué de votre liste et pourra être restauré.`)) return;

    this.clientService.archiveClient(this.garageId, this.clientId).subscribe({
      next: () => {
        this.toastService.success('Client archivé.');
        this.router.navigate(['/clients']);
      },
      error: () => {
        this.error = 'Impossible d\'archiver ce client.';
        this.toastService.error('Impossible d\'archiver ce client.');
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

  isMotOverdue(dateStr: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date();
  }

  getInitials(): string {
    if (!this.client) return '';
    return ((this.client.firstName?.[0] || '') + (this.client.lastName?.[0] || '')).toUpperCase();
  }

  getAvatarTone(): number {
    if (!this.client) return 1;
    return avatarTone(`${this.client.firstName} ${this.client.lastName}`);
  }
}
