import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ClientPortalService } from '../../../core/services/client-portal.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-portal-repairs',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './portal-repairs.component.html',
  styleUrl: './portal-repairs.component.scss'
})
export class PortalRepairsComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  orders: any[] = [];
  loading = true;
  activeFilter = 'ALL';
  searchQuery = '';

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'En cours', value: 'IN_PROGRESS' },
    { label: 'Attente pièces', value: 'WAITING_PARTS' },
    { label: 'Terminé', value: 'COMPLETED' },
    { label: 'Facturé', value: 'INVOICED' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', PENDING: 'En attente', IN_PROGRESS: 'En cours',
    WAITING_PARTS: 'Pièces attendues', COMPLETED: 'Terminé', INVOICED: 'Facturé', CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    this.portalService.getRepairOrders().subscribe({
      next: (o) => { this.orders = o; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  get filteredOrders(): any[] {
    let result = this.orders;
    if (this.activeFilter !== 'ALL') {
      result = result.filter(ro => ro.status === this.activeFilter);
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(ro =>
        ro.orderNumber?.toLowerCase().includes(query) ||
        ro.vehicleInfo?.toLowerCase().includes(query) ||
        ro.description?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.orders.length;
    return this.orders.filter(ro => ro.status === status).length;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }
}
