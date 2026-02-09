import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { Invoice } from '../../../core/models/invoice.model';

@Component({
  selector: 'app-invoice-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './invoice-list.component.html',
  styleUrl: './invoice-list.component.scss'
})
export class InvoiceListComponent implements OnInit {
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);

  invoices: Invoice[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;

  ngOnInit(): void {
    this.loadInvoices();
  }

  loadInvoices(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.invoiceService.getInvoices(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.invoices = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  goToPage(p: number): void {
    this.page = p;
    this.loadInvoices();
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  updateStatus(id: string, status: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.invoiceService.updateStatus(garageId, id, status).subscribe({
      next: () => this.loadInvoices()
    });
  }
}
