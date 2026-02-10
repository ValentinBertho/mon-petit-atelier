import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-invoices',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './portal-invoices.component.html',
  styleUrl: './portal-invoices.component.scss'
})
export class PortalInvoicesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  invoices: any[] = [];
  loading = true;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', ISSUED: 'Emise', PAID: 'Payee', OVERDUE: 'En retard', CANCELLED: 'Annulee'
  };

  ngOnInit(): void {
    this.portalService.getInvoices().subscribe({
      next: (i) => { this.invoices = i; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }
}
