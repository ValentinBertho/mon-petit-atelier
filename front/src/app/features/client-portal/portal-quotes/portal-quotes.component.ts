import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-portal-quotes',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './portal-quotes.component.html',
  styleUrl: './portal-quotes.component.scss'
})
export class PortalQuotesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private confirmService = inject(ConfirmDialogService);
  quotes: any[] = [];
  loading = true;
  updating: Record<string, boolean> = {};
  activeFilter = 'ALL';
  searchQuery = '';
  quoteRequestMessage = '';
  requestingQuote = false;

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'À valider', value: 'SENT' },
    { label: 'Accepté', value: 'ACCEPTED' },
    { label: 'Refusé', value: 'REFUSED' },
    { label: 'Expiré', value: 'EXPIRED' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Demande envoyée', SENT: 'À valider', ACCEPTED: 'Accepté', REFUSED: 'Refusé', EXPIRED: 'Expiré'
  };

  ngOnInit(): void {
    this.loadQuotes();
  }

  loadQuotes(): void {
    this.loading = true;
    this.portalService.getQuotes().subscribe({
      next: (q) => { this.quotes = q; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  get filteredQuotes(): any[] {
    let result = this.quotes;
    if (this.activeFilter !== 'ALL') {
      result = result.filter(q => q.status === this.activeFilter);
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(q =>
        q.quoteNumber?.toLowerCase().includes(query) ||
        q.vehicleInfo?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.quotes.length;
    return this.quotes.filter(q => q.status === status).length;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }



  requestQuote(): void {
    if (!this.quoteRequestMessage.trim()) return;
    this.requestingQuote = true;
    this.portalService.requestQuote({ message: this.quoteRequestMessage.trim() }).subscribe({
      next: () => {
        this.quoteRequestMessage = '';
        this.requestingQuote = false;
        this.loadQuotes();
      },
      error: () => this.requestingQuote = false
    });
  }

  async acceptQuote(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Accepter ce devis ?')) return;
    this.updating[id] = true;
    this.portalService.updateQuoteStatus(id, 'ACCEPTED').subscribe({
      next: () => {
        this.updating[id] = false;
        this.loadQuotes();
      },
      error: () => {
        this.updating[id] = false;
      }
    });
  }

  async refuseQuote(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Refuser ce devis ?')) return;
    this.updating[id] = true;
    this.portalService.updateQuoteStatus(id, 'REFUSED').subscribe({
      next: () => {
        this.updating[id] = false;
        this.loadQuotes();
      },
      error: () => {
        this.updating[id] = false;
      }
    });
  }
}
