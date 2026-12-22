import { Component, OnInit, OnDestroy, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { QuoteService } from '../../../core/services/quote.service';
import { AuthService } from '../../../core/services/auth.service';
import { Quote } from '../../../core/models/quote.model';
import { BadgeComponent, SpinnerComponent, CardComponent, VideoHelpComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface StatusTab {
  label: string;
  value: string;
}
import { quoteDeliveryMessage } from '../../../core/models/email-delivery.model';

@Component({
  selector: 'app-quote-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, BadgeComponent, SpinnerComponent, CardComponent, VideoHelpComponent],
  templateUrl: './quote-list.component.html',
  styleUrl: './quote-list.component.scss'
})
export class QuoteListComponent implements OnInit, OnDestroy {
  private quoteService = inject(QuoteService);
  private authService = inject(AuthService);
  /** Conversion en facture réservée au propriétaire. */
  readonly isOwner = this.authService.isGarageOwner();
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  private toastService = inject(ToastService);
  private router = inject(Router);

  quotes: Quote[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;
  activeFilter = 'ALL';
  searchQuery = '';

  // ── CRM split-view ────────────────────────────────────────────────────────
  selectedQuote: Quote | null = null;
  isDesktop = false;

  statusTabs: StatusTab[] = [
    { label: 'Tous', value: 'ALL' },
    { label: 'Brouillon', value: 'DRAFT' },
    { label: 'Envoyé', value: 'SENT' },
    { label: 'Accepté', value: 'ACCEPTED' },
    { label: 'Refusé', value: 'REFUSED' },
    { label: 'Expiré', value: 'EXPIRED' },
    { label: 'Annulé', value: 'CANCELLED' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    SENT: 'Envoyé',
    ACCEPTED: 'Accepté',
    REFUSED: 'Refusé',
    EXPIRED: 'Expiré',
    CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    this.checkViewport();
    this.loadQuotes();
  }

  ngOnDestroy(): void {}

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
    if (!this.isDesktop) this.selectedQuote = null;
  }

  selectQuote(q: Quote): void {
    if (!this.isDesktop) {
      this.router.navigate(['/quotes', q.id]);
      return;
    }
    this.selectedQuote = this.selectedQuote?.id === q.id ? null : q;
  }

  closeRail(): void {
    this.selectedQuote = null;
  }

  loadQuotes(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.quoteService.getQuotes(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.quotes = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  get filteredQuotes(): Quote[] {
    let result = this.quotes;
    if (this.activeFilter === 'ALL') {
      result = result.filter(q => q.status !== 'CANCELLED');
    } else {
      result = result.filter(q => q.status === this.activeFilter);
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(q =>
        q.quoteNumber?.toLowerCase().includes(query) ||
        q.clientFullName?.toLowerCase().includes(query) ||
        q.vehicleInfo?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  /** Même périmètre que l'onglet « Tous » (annulés exclus) quand toute la liste tient sur une page. */
  get headerCount(): number {
    return this.totalPages <= 1 ? this.getFilterCount('ALL') : this.totalElements;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.quotes.filter(q => q.status !== 'CANCELLED').length;
    return this.quotes.filter(q => q.status === status).length;
  }

  goToPage(p: number): void {
    if (p < 0 || p >= this.totalPages) return;
    this.page = p;
    this.loadQuotes();
  }

  get pages(): number[] {
    const result: number[] = [];
    const start = Math.max(0, this.page - 2);
    const end = Math.min(this.totalPages - 1, this.page + 2);
    for (let i = start; i <= end; i++) {
      result.push(i);
    }
    return result;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }

  duplicateQuote(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.quoteService.duplicateQuote(garageId, id).subscribe({
      next: (newQuote) => {
        this.toastService.success('Devis dupliqué');
        this.router.navigate(['/quotes', newQuote.id]);
      },
      error: () => {
        this.toastService.error('Erreur lors de la duplication');
      }
    });
  }

  sendingQuoteId: string | null = null;

  sendByEmail(id: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || this.sendingQuoteId) return;
    this.sendingQuoteId = id;
    this.quoteService.sendByEmail(garageId, id).subscribe({
      next: (updated) => {
        this.sendingQuoteId = null;
        const message = quoteDeliveryMessage(updated.emailDelivery);
        this.toastService[message.level](message.text);
        this.loadQuotes();
      },
      error: () => {
        this.sendingQuoteId = null;
        this.toastService.error("Erreur lors de l'envoi du devis");
      }
    });
  }

  updateStatus(id: string, status: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const statusMessages: Record<string, string> = {
      'ACCEPTED': 'Devis accepté 🎉',
      'REFUSED': 'Devis refusé',
      'EXPIRED': 'Devis expiré'
    };

    this.quoteService.updateStatus(garageId, id, status).subscribe({
      next: () => {
        this.toastService.success(statusMessages[status] || 'Statut mis à jour');
        this.loadQuotes();
      },
      error: () => {
        this.toastService.error('Erreur lors de la mise à jour du statut');
      }
    });
  }

}
