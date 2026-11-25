import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { catchError, of } from 'rxjs';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { AuthService } from '../../../core/services/auth.service';
import { VideoHelpComponent } from '../../../shared/components/video-help/video-help.component';

@Component({
  selector: 'app-portal-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, VideoHelpComponent],
  templateUrl: './portal-dashboard.component.html',
  styleUrl: './portal-dashboard.component.scss'
})
export class PortalDashboardComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private authService = inject(AuthService);

  get currentUser() { return this.authService.getCurrentUser(); }
  get userInitials(): string {
    const u = this.currentUser;
    if (!u) return '?';
    return ((u.firstName?.charAt(0) ?? '') + (u.lastName?.charAt(0) ?? '')).toUpperCase();
  }

  dashboard: any = null;

  /** Client suivi uniquement par des ateliers vélo : la vidéo de l'espace client en version vélo. */
  get bikeOnly(): boolean {
    const garages: any[] = this.dashboard?.garages || [];
    return garages.length > 0 && garages.every(g => g.garageType === 'CYCLE');
  }
  vehicles: any[] = [];
  loading = true;

  /** L'API renvoie la liste des ateliers de la personne (une fiche par atelier). */
  get garages(): any[] { return this.dashboard?.garages || []; }

  /** L'atelier à mettre en avant : le seul, sinon aucun (le bouton mène alors à « Mes ateliers »). */
  get singleGarage(): any | null { return this.garages.length === 1 ? this.garages[0] : null; }

  get bookingLink(): any[] {
    return this.singleGarage?.slug ? ['/garage', this.singleGarage.slug, 'book'] : ['/mon-espace/garages'];
  }

  readonly statusLabels: Record<string, string> = {
    PENDING: 'À confirmer', CONFIRMED: 'Confirmé', IN_PROGRESS: 'En cours',
    COMPLETED: 'Terminé', CANCELLED: 'Annulé',
    WAITING_PARTS: 'Attente pièces', INVOICED: 'Facturé',
    DRAFT: 'Brouillon', ISSUED: 'Émise', PAID: 'Payée',
    OVERDUE: 'En retard', PARTIALLY_PAID: 'Acompte versé'
  };

  ngOnInit(): void {
    forkJoin({
      dashboard: this.portalService.getDashboard().pipe(catchError(() => of(null))),
      vehicles: this.portalService.getVehicles().pipe(catchError(() => of([])))
    }).subscribe({
      next: ({ dashboard, vehicles }) => {
        this.dashboard = dashboard;
        this.vehicles = vehicles || [];
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  getAlerts(): { type: 'urgent' | 'info'; icon: string; message: string; link?: any[] }[] {
    if (!this.dashboard) return [];
    const alerts: { type: 'urgent' | 'info'; icon: string; message: string; link?: any[] }[] = [];
    const today = new Date();
    today.setHours(0, 0, 0, 0);

    // Overdue invoices
    const overdueInvoices = (this.dashboard.unpaidInvoices || []).filter((inv: any) => inv.status === 'OVERDUE');
    if (overdueInvoices.length === 1) {
      alerts.push({ type: 'urgent', icon: '⚠️', message: `Vous avez une facture en retard de paiement (${overdueInvoices[0].invoiceNumber}).`, link: ['/mon-espace/factures', overdueInvoices[0].id] });
    } else if (overdueInvoices.length > 1) {
      alerts.push({ type: 'urgent', icon: '⚠️', message: `${overdueInvoices.length} factures sont en retard de paiement.`, link: ['/mon-espace/factures'] });
    }

    // Repair orders waiting for parts
    const waitingOrders = (this.dashboard.activeRepairOrders || []).filter((ro: any) => ro.status === 'WAITING_PARTS');
    for (const ro of waitingOrders) {
      alerts.push({ type: 'info', icon: '🔧', message: `Votre véhicule (${ro.orderNumber}) est en attente de pièces. Vous serez notifié dès la reprise.`, link: ['/mon-espace/reparations', ro.id] });
    }

    // Vehicle CT / service date alerts
    for (const v of this.vehicles) {
      const vehicleName = [v.brand, v.model].filter(Boolean).join(' ') || v.registrationNumber || 'Véhicule';
      if (v.nextMotDate) {
        const motDate = new Date(v.nextMotDate);
        const diffDays = Math.ceil((motDate.getTime() - today.getTime()) / 86400000);
        if (diffDays < 0) {
          alerts.push({ type: 'urgent', icon: '🚨', message: `Contrôle technique dépassé pour ${vehicleName} (échéance : ${this.formatDate(motDate)}).`, link: ['/mon-espace/vehicules'] });
        } else if (diffDays <= 60) {
          alerts.push({ type: 'info', icon: '🔔', message: `Contrôle technique de ${vehicleName} dans ${diffDays} jour${diffDays > 1 ? 's' : ''} (${this.formatDate(motDate)}).`, link: ['/mon-espace/vehicules'] });
        }
      }
      if (v.nextServiceDate) {
        const serviceDate = new Date(v.nextServiceDate);
        const diffDays = Math.ceil((serviceDate.getTime() - today.getTime()) / 86400000);
        if (diffDays < 0) {
          alerts.push({ type: 'urgent', icon: '🛠️', message: `Révision dépassée pour ${vehicleName} (échéance : ${this.formatDate(serviceDate)}).`, link: ['/mon-espace/vehicules'] });
        } else if (diffDays <= 60) {
          alerts.push({ type: 'info', icon: '🛠️', message: `Révision de ${vehicleName} dans ${diffDays} jour${diffDays > 1 ? 's' : ''} (${this.formatDate(serviceDate)}).`, link: ['/mon-espace/vehicules'] });
        }
      }
    }

    return alerts;
  }

  private formatDate(d: Date): string {
    return d.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }
}
