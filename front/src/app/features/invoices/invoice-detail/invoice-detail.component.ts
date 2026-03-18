import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { Invoice } from '../../../core/models/invoice.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ToastService } from '../../../shared/components/toast/toast.service';

@Component({
  selector: 'app-invoice-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './invoice-detail.component.html',
  styleUrl: './invoice-detail.component.scss'
})
export class InvoiceDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  invoice: Invoice | null = null;
  loading = true;
  updatingStatus = false;
  sendingEmail = false;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    ISSUED: 'Emise',
    PAID: 'Payee',
    OVERDUE: 'En retard',
    CANCELLED: 'Annulee'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();
    if (!id || !garageId) return;

    this.invoiceService.getInvoice(garageId, id).subscribe({
      next: (inv) => {
        this.invoice = inv;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status;
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }

  updateStatus(status: string): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.updatingStatus = true;
    this.invoiceService.updateStatus(garageId, this.invoice.id, status).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.updatingStatus = false;
        this.toastService.success('Statut mis à jour.');
      },
      error: () => {
        this.updatingStatus = false;
        this.toastService.error('Impossible de modifier le statut.');
      }
    });
  }

  sendByEmail(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.sendingEmail = true;
    this.invoiceService.sendByEmail(garageId, this.invoice.id).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.sendingEmail = false;
        this.toastService.success('Facture envoyée par email.');
      },
      error: () => {
        this.sendingEmail = false;
        this.toastService.error('Erreur lors de l\'envoi.');
      }
    });
  }

  canTransitionTo(status: string): boolean {
    if (!this.invoice) return false;
    const transitions: Record<string, string[]> = {
      DRAFT: ['ISSUED'],
      ISSUED: ['PAID', 'OVERDUE', 'CANCELLED'],
      OVERDUE: ['PAID', 'CANCELLED']
    };
    return (transitions[this.invoice.status] || []).includes(status);
  }

  downloadPdf(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.invoiceService.downloadPdf(garageId, this.invoice.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Facture-${this.invoice!.invoiceNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        this.toastService.success('PDF téléchargé.');
      },
      error: (err) => {
        console.error('Error downloading PDF:', err);
        this.toastService.error('Erreur lors du téléchargement du PDF.');
      }
    });
  }

  printInvoice(): void {
    window.print();
  }
}
