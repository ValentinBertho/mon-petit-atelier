import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { QuoteService } from '../../../core/services/quote.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Quote } from '../../../core/models/quote.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-quote-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './quote-detail.component.html',
  styleUrl: './quote-detail.component.scss'
})
export class QuoteDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private quoteService = inject(QuoteService);
  private invoiceService = inject(InvoiceService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);

  quote: Quote | null = null;
  loading = true;
  updatingStatus = false;
  sendingEmail = false;
  creatingInvoice = false;
  creatingRepairOrder = false;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    SENT: 'Envoye',
    ACCEPTED: 'Accepte',
    REFUSED: 'Refuse',
    EXPIRED: 'Expire'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const garageId = this.authService.getGarageId();
    if (!id || !garageId) return;

    this.quoteService.getQuote(garageId, id).subscribe({
      next: (q) => {
        this.quote = q;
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
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.updatingStatus = true;
    this.quoteService.updateStatus(garageId, this.quote.id, status).subscribe({
      next: (updated) => {
        this.quote = updated;
        this.updatingStatus = false;
      },
      error: () => {
        this.updatingStatus = false;
      }
    });
  }

  sendByEmail(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.sendingEmail = true;
    this.quoteService.sendByEmail(garageId, this.quote.id).subscribe({
      next: (updated) => {
        this.quote = updated;
        this.sendingEmail = false;
      },
      error: () => {
        this.sendingEmail = false;
      }
    });
  }

  createInvoice(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingInvoice = true;
    this.invoiceService.createFromQuote(garageId, this.quote.id).subscribe({
      next: (invoice) => {
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: () => {
        this.creatingInvoice = false;
      }
    });
  }

  deleteQuote(): void{
    
  }

  createRepairOrder(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingRepairOrder = true;
    this.repairOrderService.createFromQuote(garageId, this.quote.id).subscribe({
      next: (repairOrder) => {
        this.router.navigate(['/repair-orders', repairOrder.id]);
      },
      error: () => {
        this.creatingRepairOrder = false;
      }
    });
  }

  canTransitionTo(status: string): boolean {
    if (!this.quote) return false;
    const transitions: Record<string, string[]> = {
      DRAFT: ['SENT'],
      SENT: ['ACCEPTED', 'REFUSED']
    };
    return (transitions[this.quote.status] || []).includes(status);
  }

  downloadPdf(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.quoteService.downloadPdf(garageId, this.quote.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Devis-${this.quote!.quoteNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
      },
      error: (err) => {
        console.error('Error downloading PDF:', err);
        alert('Erreur lors du téléchargement du PDF');
      }
    });
  }

  printQuote(): void {
    window.print();
  }
}
