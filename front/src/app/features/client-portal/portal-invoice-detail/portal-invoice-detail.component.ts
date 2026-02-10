import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-invoice-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './portal-invoice-detail.component.html',
  styleUrl: './portal-invoice-detail.component.scss'
})
export class PortalInvoiceDetailComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);

  invoice: any = null;
  loading = true;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    ISSUED: 'Emise',
    PAID: 'Payee',
    OVERDUE: 'En retard'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.loadInvoice(id);
    }
  }

  loadInvoice(id: string): void {
    this.loading = true;
    this.portalService.getInvoice(id).subscribe({
      next: (data) => {
        this.invoice = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }
}
