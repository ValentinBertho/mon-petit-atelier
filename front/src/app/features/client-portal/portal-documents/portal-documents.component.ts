import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

interface Document {
  id: string;
  type: 'QUOTE' | 'REPAIR_ORDER' | 'INVOICE';
  number: string;
  status: string;
  date: string;
  amount?: number;
  description?: string;
  route: string[];
}

@Component({
  selector: 'app-portal-documents',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './portal-documents.component.html',
  styleUrl: './portal-documents.component.scss'
})
export class PortalDocumentsComponent implements OnInit {
  private portalService = inject(ClientPortalService);

  loading = true;
  documents: Document[] = [];
  filterType: 'ALL' | 'QUOTE' | 'REPAIR_ORDER' | 'INVOICE' = 'ALL';

  readonly typeLabels: Record<string, string> = {
    QUOTE: 'Devis',
    REPAIR_ORDER: 'Ordre de réparation',
    INVOICE: 'Facture'
  };

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Demande envoyée', SENT: 'À valider', ACCEPTED: 'Accepté', REFUSED: 'Refusé', EXPIRED: 'Expiré',
    IN_PROGRESS: 'En cours', WAITING_PARTS: 'Attente pièces', COMPLETED: 'Terminé', INVOICED: 'Facturé', CANCELLED: 'Annulé',
    ISSUED: 'Émise', PAID: 'Payée', PARTIALLY_PAID: 'Acompte versé', OVERDUE: 'En retard'
  };

  ngOnInit(): void {
    let loaded = 0;
    const all: Document[] = [];
    const checkDone = () => { if (++loaded === 3) { this.documents = all.sort((a, b) => b.date.localeCompare(a.date)); this.loading = false; } };

    this.portalService.getQuotes().subscribe({
      next: (items) => {
        for (const q of items) all.push({ id: q.id, type: 'QUOTE', number: q.quoteNumber, status: q.status, date: q.createdAt, amount: q.totalTtc, route: ['/mon-espace/devis', q.id] });
        checkDone();
      },
      error: () => checkDone()
    });

    this.portalService.getRepairOrders().subscribe({
      next: (items) => {
        for (const r of items) all.push({ id: r.id, type: 'REPAIR_ORDER', number: r.orderNumber, status: r.status, date: r.createdAt, amount: r.totalAmount, description: r.description, route: ['/mon-espace/reparations', r.id] });
        checkDone();
      },
      error: () => checkDone()
    });

    this.portalService.getInvoices().subscribe({
      next: (items) => {
        for (const inv of items) all.push({ id: inv.id, type: 'INVOICE', number: inv.invoiceNumber, status: inv.status, date: inv.createdAt, amount: inv.totalTtc, route: ['/mon-espace/factures', inv.id] });
        checkDone();
      },
      error: () => checkDone()
    });
  }

  get filteredDocuments(): Document[] {
    if (this.filterType === 'ALL') return this.documents;
    return this.documents.filter(d => d.type === this.filterType);
  }
}
