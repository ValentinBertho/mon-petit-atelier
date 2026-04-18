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
  selector: 'app-portal-invoices',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './portal-invoices.component.html',
  styleUrl: './portal-invoices.component.scss'
})
export class PortalInvoicesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  invoices: any[] = [];
  loading = true;
  activeFilter = 'ALL';
  searchQuery = '';

  statusTabs: StatusTab[] = [
    { label: 'Toutes', value: 'ALL' },
    { label: 'Émise', value: 'ISSUED' },
    { label: 'Acompte versé', value: 'PARTIALLY_PAID' },
    { label: 'Payée', value: 'PAID' },
    { label: 'En retard', value: 'OVERDUE' },
    { label: 'Avoirs', value: 'CREDIT_NOTE' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', ISSUED: 'Emise', PARTIALLY_PAID: 'Acompte versé', PAID: 'Payee', OVERDUE: 'En retard', CANCELLED: 'Annulee'
  };

  ngOnInit(): void {
    this.portalService.getInvoices().subscribe({
      next: (i) => { this.invoices = i; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  get filteredInvoices(): any[] {
    let result = this.invoices;
    if (this.activeFilter === 'CREDIT_NOTE') {
      result = result.filter(inv => inv.type === 'CREDIT_NOTE');
    } else if (this.activeFilter !== 'ALL') {
      result = result.filter(inv => inv.status === this.activeFilter && inv.type !== 'CREDIT_NOTE');
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(inv =>
        inv.invoiceNumber?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.invoices.length;
    if (status === 'CREDIT_NOTE') return this.invoices.filter(inv => inv.type === 'CREDIT_NOTE').length;
    return this.invoices.filter(inv => inv.status === status && inv.type !== 'CREDIT_NOTE').length;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }
}
