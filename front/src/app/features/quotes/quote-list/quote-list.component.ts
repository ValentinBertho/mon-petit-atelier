import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { QuoteService } from '../../../core/services/quote.service';
import { AuthService } from '../../../core/services/auth.service';
import { Quote } from '../../../core/models/quote.model';

@Component({
  selector: 'app-quote-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './quote-list.component.html',
  styleUrl: './quote-list.component.scss'
})
export class QuoteListComponent implements OnInit {
  private quoteService = inject(QuoteService);
  private authService = inject(AuthService);

  quotes: Quote[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;

  ngOnInit(): void {
    this.loadQuotes();
  }

  loadQuotes(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.quoteService.getQuotes(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.quotes = data.content || [];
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
    this.loadQuotes();
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  updateStatus(id: string, status: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.quoteService.updateStatus(garageId, id, status).subscribe({
      next: () => this.loadQuotes()
    });
  }

  deleteQuote(id: string): void {
    if (!confirm('Supprimer ce devis ?')) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.quoteService.deleteQuote(garageId, id).subscribe({
      next: () => this.loadQuotes()
    });
  }
}
