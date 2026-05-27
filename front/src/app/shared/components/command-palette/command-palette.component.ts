import { Component, EventEmitter, HostListener, inject, OnDestroy, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, switchMap, takeUntil } from 'rxjs';
import { SearchResults, SearchService } from '../../../core/services/search.service';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-command-palette',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="cp-backdrop" (click)="close.emit()"></div>
    <div class="cp-container">
      <div class="cp-input-row">
        <svg class="cp-search-icon" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>
        </svg>
        <input
          #searchInput
          class="cp-input"
          type="text"
          [(ngModel)]="query"
          (ngModelChange)="onQueryChange($event)"
          placeholder="Rechercher client, plaque, devis, facture..."
          autofocus
        />
        <kbd class="cp-kbd">Esc</kbd>
      </div>

      <div class="cp-results" *ngIf="results">
        <div *ngIf="hasResults; else noResults">
          <div class="cp-group" *ngIf="results.clients.length > 0">
            <div class="cp-group-label">Clients</div>
            <button class="cp-item" *ngFor="let c of results.clients" (click)="navigate('/clients/' + c.id)">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
              <span class="cp-item-text">{{ c.firstName }} {{ c.lastName }}</span>
              <span class="cp-item-meta" *ngIf="c.phone">{{ c.phone }}</span>
            </button>
          </div>

          <div class="cp-group" *ngIf="results.vehicles.length > 0">
            <div class="cp-group-label">Véhicules</div>
            <button class="cp-item" *ngFor="let v of results.vehicles" (click)="navigate('/vehicles/' + v.id)">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M5 17H3a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1l2-3h8l2 3h1a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-2"/></svg>
              <span class="cp-item-text">{{ v.registrationNumber }} — {{ v.brand }} {{ v.model }}</span>
              <span class="cp-item-meta" *ngIf="v.clientFullName">{{ v.clientFullName }}</span>
            </button>
          </div>

          <div class="cp-group" *ngIf="results.repairOrders.length > 0">
            <div class="cp-group-label">Ordres de réparation</div>
            <button class="cp-item" *ngFor="let r of results.repairOrders" (click)="navigate('/repair-orders/' + r.id)">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg>
              <span class="cp-item-text">{{ r.orderNumber }}</span>
              <span class="cp-item-meta">{{ r.clientFullName }}</span>
            </button>
          </div>

          <div class="cp-group" *ngIf="results.quotes.length > 0">
            <div class="cp-group-label">Devis</div>
            <button class="cp-item" *ngFor="let q of results.quotes" (click)="navigate('/quotes/' + q.id)">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
              <span class="cp-item-text">{{ q.quoteNumber }}</span>
              <span class="cp-item-meta">{{ q.clientFullName }}</span>
            </button>
          </div>

          <div class="cp-group" *ngIf="results.invoices.length > 0">
            <div class="cp-group-label">Factures</div>
            <button class="cp-item" *ngFor="let i of results.invoices" (click)="navigate('/invoices/' + i.id)">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
              <span class="cp-item-text">{{ i.invoiceNumber }}</span>
              <span class="cp-item-meta">{{ i.clientFullName }}</span>
            </button>
          </div>
        </div>

        <ng-template #noResults>
          <div class="cp-empty" *ngIf="query.length >= 2">Aucun résultat pour « {{ query }} »</div>
        </ng-template>
      </div>

      <div class="cp-footer">
        <span>Naviguer avec <kbd>Enter</kbd></span>
        <span>Fermer avec <kbd>Esc</kbd></span>
      </div>
    </div>
  `,
  styles: [`
    .cp-backdrop {
      position: fixed; inset: 0; background: rgba(0,0,0,.45); z-index: 9998;
    }
    .cp-container {
      position: fixed; top: 15vh; left: 50%; transform: translateX(-50%);
      width: min(600px, 92vw); max-height: 70vh; background: var(--paper, #fff);
      border-radius: 12px; box-shadow: 0 24px 64px rgba(0,0,0,.2); z-index: 9999;
      display: flex; flex-direction: column; overflow: hidden;
    }
    .cp-input-row {
      display: flex; align-items: center; gap: 10px;
      padding: 14px 16px; border-bottom: 1px solid var(--border, #e5e7eb);
    }
    .cp-search-icon { flex-shrink: 0; opacity: .45; }
    .cp-input {
      flex: 1; border: none; outline: none; font-size: 1rem;
      background: transparent; color: var(--text, #111);
    }
    .cp-kbd {
      font-size: .7rem; padding: 2px 6px; border-radius: 4px;
      border: 1px solid var(--border, #d1d5db); color: var(--text-secondary, #6b7280);
      background: var(--paper-2, #f9fafb);
    }
    .cp-results {
      overflow-y: auto; flex: 1; padding: 8px 0;
    }
    .cp-group { margin-bottom: 4px; }
    .cp-group-label {
      padding: 4px 16px; font-size: .7rem; font-weight: 600; text-transform: uppercase;
      color: var(--text-secondary, #6b7280); letter-spacing: .04em;
    }
    .cp-item {
      display: flex; align-items: center; gap: 10px; width: 100%;
      padding: 8px 16px; border: none; background: transparent; cursor: pointer;
      font-size: .875rem; text-align: left; color: var(--text, #111);
      transition: background .1s;
    }
    .cp-item:hover { background: var(--hover, #f3f4f6); }
    .cp-item svg { flex-shrink: 0; opacity: .5; }
    .cp-item-text { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .cp-item-meta {
      font-size: .75rem; color: var(--text-secondary, #9ca3af); flex-shrink: 0;
    }
    .cp-empty {
      padding: 24px 16px; text-align: center; color: var(--text-secondary, #6b7280); font-size: .875rem;
    }
    .cp-footer {
      display: flex; justify-content: center; gap: 16px;
      padding: 8px 16px; border-top: 1px solid var(--border, #e5e7eb);
      font-size: .7rem; color: var(--text-secondary, #9ca3af);
    }
    .cp-footer kbd {
      font-size: .65rem; padding: 1px 4px; border-radius: 3px;
      border: 1px solid var(--border, #d1d5db); margin: 0 2px;
    }
  `]
})
export class CommandPaletteComponent implements OnDestroy {
  @Output() close = new EventEmitter<void>();

  private searchService = inject(SearchService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private destroy$ = new Subject<void>();
  private searchSubject$ = new Subject<string>();

  query = '';
  results: SearchResults | null = null;

  constructor() {
    this.searchSubject$.pipe(
      debounceTime(300),
      distinctUntilChanged(),
      switchMap(q => {
        const garageId = this.authService.getGarageId();
        if (!garageId || q.length < 2) {
          this.results = null;
          return [];
        }
        return this.searchService.search(garageId, q);
      }),
      takeUntil(this.destroy$)
    ).subscribe(results => this.results = results);
  }

  get hasResults(): boolean {
    if (!this.results) return false;
    return this.results.clients.length > 0 || this.results.vehicles.length > 0
      || this.results.repairOrders.length > 0 || this.results.invoices.length > 0
      || this.results.quotes.length > 0;
  }

  onQueryChange(q: string): void {
    this.searchSubject$.next(q);
  }

  navigate(path: string): void {
    this.close.emit();
    this.router.navigateByUrl(path);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.close.emit();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
