import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ClientPortalService } from '../../../core/services/client-portal.service';

@Component({
  selector: 'app-portal-quotes',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './portal-quotes.component.html',
  styleUrl: './portal-quotes.component.scss'
})
export class PortalQuotesComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  quotes: any[] = [];
  loading = true;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', SENT: 'Envoye', ACCEPTED: 'Accepte', REFUSED: 'Refuse', EXPIRED: 'Expire'
  };

  ngOnInit(): void {
    this.portalService.getQuotes().subscribe({
      next: (q) => { this.quotes = q; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }
}
