import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-quote-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './portal-quote-detail.component.html',
  styleUrl: './portal-quote-detail.component.scss'
})
export class PortalQuoteDetailComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);

  quote: any = null;
  loading = true;
  updating = false;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    SENT: 'Envoye',
    ACCEPTED: 'Accepte',
    REFUSED: 'Refuse'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.loadQuote(id);
    }
  }

  loadQuote(id: string): void {
    this.loading = true;
    this.portalService.getQuote(id).subscribe({
      next: (data) => {
        this.quote = data;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  acceptQuote(): void {
    if (!confirm('Accepter ce devis ?')) return;
    this.updating = true;
    this.portalService.updateQuoteStatus(this.quote.id, 'ACCEPTED').subscribe({
      next: (data) => {
        this.quote = data;
        this.updating = false;
      },
      error: () => {
        this.updating = false;
      }
    });
  }

  refuseQuote(): void {
    if (!confirm('Refuser ce devis ?')) return;
    this.updating = true;
    this.portalService.updateQuoteStatus(this.quote.id, 'REFUSED').subscribe({
      next: (data) => {
        this.quote = data;
        this.updating = false;
      },
      error: () => {
        this.updating = false;
      }
    });
  }

  downloadPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;

    this.portalService.downloadQuotePdf(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Devis-${this.quote.quoteNumber}.pdf`;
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
}
