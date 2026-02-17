import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { QuoteService } from '../../../core/services/quote.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-repair-order-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './repair-order-detail.component.html',
  styleUrl: './repair-order-detail.component.scss'
})
export class RepairOrderDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private repairOrderService = inject(RepairOrderService);
  private quoteService = inject(QuoteService);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);

  repairOrder: RepairOrder | null = null;
  loading = true;
  updatingStatus = false;
  creatingQuote = false;
  creatingInvoice = false;
  error = '';

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    IN_PROGRESS: 'En cours',
    WAITING_PARTS: 'Attente pieces',
    COMPLETED: 'Termine',
    INVOICED: 'Facture',
    CANCELLED: 'Annule'
  };

  readonly lineTypeLabels: Record<string, string> = {
    PART: 'Piece',
    LABOR: 'Main d\'oeuvre',
    OTHER: 'Autre'
  };

  private garageId = '';
  private id = '';

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';

    if (!this.id || !this.garageId) return;

    this.repairOrderService.getRepairOrder(this.garageId, this.id).subscribe({
      next: (ro) => {
        this.repairOrder = ro;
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

  getLineTypeLabel(type: string): string {
    return this.lineTypeLabels[type] || type;
  }

  getLineTypeBadgeClass(type: string): string {
    switch (type) {
      case 'PART': return 'line-badge line-badge-part';
      case 'LABOR': return 'line-badge line-badge-labor';
      default: return 'line-badge line-badge-other';
    }
  }

  updateStatus(status: string): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.updatingStatus = true;
    this.repairOrderService.updateStatus(garageId, this.repairOrder.id, status).subscribe({
      next: (updated) => {
        this.repairOrder = updated;
        this.updatingStatus = false;
      },
      error: () => {
        this.updatingStatus = false;
      }
    });
  }

  downloadPdf(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.repairOrderService.downloadPdf(garageId, this.repairOrder.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `OR-${this.repairOrder!.orderNumber}.pdf`;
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

  printOrder(): void {
    window.print();
  }

  createQuote(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingQuote = true;
    this.quoteService.createFromRepairOrder(garageId, this.repairOrder.id).subscribe({
      next: (quote) => {
        this.router.navigate(['/quotes', quote.id]);
      },
      error: () => {
        this.creatingQuote = false;
      }
    });
  }

  deleteRepairOrder(): void{
    if (!this.repairOrder) return;
    
    const garageId = this.authService.getGarageId();

    const idORder = `${this.repairOrder.id}`;
    if (!confirm(`Supprimer l'OR "${idORder}" ? Cette action est irreversible.`)) return;

    this.repairOrderService.deleteRepairOrder(this.garageId, this.repairOrder.id).subscribe({
      next: () => {
        this.router.navigate(['/repair-orders']);
      },
      error: () => {
        this.error = 'Impossible de supprimer cet OR.';
      }
    });
  }

  createInvoice(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingInvoice = true;
    this.invoiceService.createFromRepairOrder(garageId, this.repairOrder.id).subscribe({
      next: (invoice) => {
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: () => {
        this.creatingInvoice = false;
      }
    });
  }

  canTransitionTo(status: string): boolean {
    if (!this.repairOrder) return false;
    const transitions: Record<string, string[]> = {
      DRAFT: ['IN_PROGRESS', 'CANCELLED'],
      IN_PROGRESS: ['WAITING_PARTS', 'COMPLETED', 'CANCELLED'],
      WAITING_PARTS: ['IN_PROGRESS', 'CANCELLED'],
      COMPLETED: ['INVOICED']
    };
    return (transitions[this.repairOrder.status] || []).includes(status);
  }
}
