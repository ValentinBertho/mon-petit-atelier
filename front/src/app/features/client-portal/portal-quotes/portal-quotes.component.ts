import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-quotes',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './portal-quotes.component.html',
  styleUrl: './portal-quotes.component.scss'
})
export class PortalQuotesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  quotes: any[] = [];
  loading = true;
  updating: Record<string, boolean> = {};

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', SENT: 'Envoye', ACCEPTED: 'Accepte', REFUSED: 'Refuse', EXPIRED: 'Expire'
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

  acceptQuote(id: string): void {
    if (!confirm('Accepter ce devis ?')) return;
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

  refuseQuote(id: string): void {
    if (!confirm('Refuser ce devis ?')) return;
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
