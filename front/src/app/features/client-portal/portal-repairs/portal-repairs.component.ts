import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-repairs',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './portal-repairs.component.html',
  styleUrl: './portal-repairs.component.scss'
})
export class PortalRepairsComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  orders: any[] = [];
  loading = true;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', PENDING: 'En attente', IN_PROGRESS: 'En cours',
    WAITING_PARTS: 'Attente pieces', COMPLETED: 'Termine', INVOICED: 'Facture', CANCELLED: 'Annule'
  };

  ngOnInit(): void {
    this.portalService.getRepairOrders().subscribe({
      next: (o) => { this.orders = o; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }
}
