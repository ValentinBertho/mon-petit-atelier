import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './portal-dashboard.component.html',
  styleUrl: './portal-dashboard.component.scss'
})
export class PortalDashboardComponent implements OnInit {
  private portalService = inject(ClientPortalService);

  dashboard: any = null;
  loading = true;

  readonly statusLabels: Record<string, string> = {
    PENDING: 'En attente', CONFIRMED: 'Confirme', IN_PROGRESS: 'En cours',
    COMPLETED: 'Termine', CANCELLED: 'Annule',
    WAITING_PARTS: 'Attente pieces', INVOICED: 'Facture',
    DRAFT: 'Brouillon', ISSUED: 'Emise', PAID: 'Payee', OVERDUE: 'En retard'
  };

  ngOnInit(): void {
    this.portalService.getDashboard().subscribe({
      next: (data) => { this.dashboard = data; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  getAlerts(): { type: 'urgent' | 'info'; icon: string; message: string; link?: any[] }[] {
    if (!this.dashboard) return [];
    const alerts: { type: 'urgent' | 'info'; icon: string; message: string; link?: any[] }[] = [];

    const overdueInvoices = (this.dashboard.unpaidInvoices || []).filter((inv: any) => inv.status === 'OVERDUE');
    if (overdueInvoices.length === 1) {
      alerts.push({ type: 'urgent', icon: '⚠️', message: `Vous avez une facture en retard de paiement (${overdueInvoices[0].invoiceNumber}).`, link: ['/mon-espace/factures', overdueInvoices[0].id] });
    } else if (overdueInvoices.length > 1) {
      alerts.push({ type: 'urgent', icon: '⚠️', message: `${overdueInvoices.length} factures sont en retard de paiement.`, link: ['/mon-espace/factures'] });
    }

    const waitingOrders = (this.dashboard.activeRepairOrders || []).filter((ro: any) => ro.status === 'WAITING_PARTS');
    for (const ro of waitingOrders) {
      alerts.push({ type: 'info', icon: '🔧', message: `Votre véhicule (${ro.orderNumber}) est en attente de pièces. Vous serez notifié dès la reprise.`, link: ['/mon-espace/reparations', ro.id] });
    }

    return alerts;
  }
}
