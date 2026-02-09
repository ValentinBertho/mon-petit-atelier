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
}
