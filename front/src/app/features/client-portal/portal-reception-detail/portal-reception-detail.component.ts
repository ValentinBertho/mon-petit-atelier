import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface CategoryGroup {
  name: string;
  items: any[];
}

@Component({
  selector: 'app-portal-reception-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  template: `
    @if (loading) {
      <app-spinner [center]="true" message="Chargement..."></app-spinner>
    }

    @if (!loading && reception) {
      <div class="cp-detail">

        <a routerLink="/mon-espace/receptions" class="back-link">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <polyline points="15 18 9 12 15 6"/>
          </svg>
          Retour aux PV
        </a>

        <div class="cp-detail-header">
          <div>
            <span class="cp-rc-type-badge" [class.cp-rc-entry]="reception.type === 'ENTRY'" [class.cp-rc-exit]="reception.type === 'EXIT'">
              {{ reception.type === 'ENTRY' ? 'Entrée' : 'Sortie' }}
            </span>
            <h1>PV de {{ reception.type === 'ENTRY' ? 'réception' : 'restitution' }}</h1>
            <p class="cp-detail-sub">{{ reception.performedAt | date:'EEEE d MMMM y à HH:mm' }}</p>
          </div>
          <button class="btn btn-primary" (click)="downloadPdf()" [disabled]="downloading">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>
            </svg>
            {{ downloading ? 'Préparation…' : 'Télécharger PDF' }}
          </button>
        </div>

        <div class="cp-info-grid">
          <div class="cp-info-card">
            <span class="cp-info-label">Véhicule</span>
            <span class="cp-info-value">{{ reception.vehicleInfo || '—' }}</span>
          </div>
          @if (reception.mileage != null) {
            <div class="cp-info-card">
              <span class="cp-info-label">Kilométrage</span>
              <span class="cp-info-value">{{ reception.mileage | number }} km</span>
            </div>
          }
          @if (reception.fuelLevel) {
            <div class="cp-info-card">
              <span class="cp-info-label">Niveau carburant</span>
              <span class="cp-info-value">{{ reception.fuelLevel }}</span>
            </div>
          }
          @if (reception.performedBy) {
            <div class="cp-info-card">
              <span class="cp-info-label">Réalisé par</span>
              <span class="cp-info-value">{{ reception.performedBy }}</span>
            </div>
          }
        </div>

        @if (reception.notes) {
          <div class="cp-section">
            <h3>Notes</h3>
            <p class="cp-notes">{{ reception.notes }}</p>
          </div>
        }

        @if (categories.length > 0) {
          <div class="cp-section">
            <h3>État du véhicule</h3>
            @for (cat of categories; track cat.name) {
              <div class="cp-cat">
                <h4 class="cp-cat-title">{{ cat.name }}</h4>
                <div class="cp-cat-items">
                  @for (item of cat.items; track item.id) {
                    <div class="cp-item">
                      <div class="cp-item-row">
                        <span class="cp-status-icon" [class]="'cp-status-' + (item.status || '').toLowerCase()">
                          {{ statusIcon(item.status) }}
                        </span>
                        <span class="cp-item-label">{{ item.label }}</span>
                        <span class="cp-status-text" [class]="'cp-status-text-' + (item.status || '').toLowerCase()">
                          {{ statusLabels[item.status] || item.status }}
                        </span>
                      </div>
                      @if (item.notes) {
                        <div class="cp-item-notes">{{ item.notes }}</div>
                      }
                      @if (item.photoUrl) {
                        <a [href]="item.photoUrl" target="_blank" rel="noopener" class="cp-item-photo">
                          <img [src]="item.photoUrl" alt="Photo" />
                        </a>
                      }
                    </div>
                  }
                </div>
              </div>
            }
          </div>
        }

      </div>
    }

    @if (!loading && !reception) {
      <div class="empty-state">
        <h3>PV introuvable</h3>
        <a routerLink="/mon-espace/receptions" class="btn btn-ghost btn-sm">Retour à la liste</a>
      </div>
    }
  `,
  styles: [`
    :host { display: block; }

    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      color: var(--text-secondary, #6b7280);
      text-decoration: none;
      font-size: 0.875rem;
      margin-bottom: 16px;
    }
    .back-link:hover { color: var(--primary, #E8531A); }

    .cp-detail-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 16px;
      margin-bottom: 24px;
      flex-wrap: wrap;
    }
    .cp-detail-header h1 {
      margin: 8px 0 4px;
      font-size: 1.5rem;
    }
    .cp-detail-sub {
      margin: 0;
      color: var(--text-secondary, #6b7280);
      font-size: 0.875rem;
    }

    .cp-rc-type-badge {
      font-size: 0.7rem;
      font-weight: 700;
      letter-spacing: 0.05em;
      padding: 4px 10px;
      border-radius: 6px;
    }
    .cp-rc-entry { background: #dcfce7; color: #166534; }
    .cp-rc-exit  { background: #dbeafe; color: #1e40af; }

    .cp-info-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
      gap: 12px;
      margin-bottom: 24px;
    }
    .cp-info-card {
      display: flex;
      flex-direction: column;
      gap: 4px;
      background: var(--paper-2, #fff);
      border: 1px solid var(--border, #e5e7eb);
      border-radius: 10px;
      padding: 12px 14px;
    }
    .cp-info-label {
      font-size: 0.7rem;
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--text-secondary, #6b7280);
    }
    .cp-info-value {
      font-weight: 600;
      font-size: 0.95rem;
    }

    .cp-section {
      background: var(--paper-2, #fff);
      border: 1px solid var(--border, #e5e7eb);
      border-radius: 12px;
      padding: 16px 18px;
      margin-bottom: 16px;
    }
    .cp-section h3 {
      margin: 0 0 12px;
      font-size: 1rem;
    }
    .cp-notes {
      margin: 0;
      white-space: pre-wrap;
      color: var(--text-primary, #111827);
      font-size: 0.9rem;
      line-height: 1.5;
    }

    .cp-cat { margin-bottom: 16px; }
    .cp-cat:last-child { margin-bottom: 0; }
    .cp-cat-title {
      margin: 0 0 8px;
      font-size: 0.825rem;
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--text-secondary, #6b7280);
    }

    .cp-cat-items {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .cp-item {
      padding: 10px 12px;
      border: 1px solid var(--border, #e5e7eb);
      border-radius: 8px;
      background: var(--paper, #fafafa);
    }
    .cp-item-row {
      display: flex;
      align-items: center;
      gap: 10px;
    }
    .cp-status-icon {
      flex: 0 0 24px;
      width: 24px;
      height: 24px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      border-radius: 50%;
      font-size: 0.875rem;
      font-weight: 700;
    }
    .cp-status-ok       { background: #dcfce7; color: #166534; }
    .cp-status-damaged  { background: #fee2e2; color: #991b1b; }
    .cp-status-missing  { background: #fef3c7; color: #92400e; }
    .cp-status-not_checked { background: #f3f4f6; color: #6b7280; }

    .cp-item-label {
      flex: 1 1 auto;
      font-size: 0.9rem;
      font-weight: 500;
    }
    .cp-status-text {
      font-size: 0.75rem;
      font-weight: 600;
    }
    .cp-status-text-ok       { color: #166534; }
    .cp-status-text-damaged  { color: #991b1b; }
    .cp-status-text-missing  { color: #92400e; }
    .cp-status-text-not_checked { color: #6b7280; }

    .cp-item-notes {
      margin-top: 6px;
      padding-left: 34px;
      font-size: 0.825rem;
      color: var(--text-secondary, #6b7280);
      white-space: pre-wrap;
    }
    .cp-item-photo {
      display: inline-block;
      margin-top: 8px;
      margin-left: 34px;
      border-radius: 6px;
      overflow: hidden;
      max-width: 140px;
    }
    .cp-item-photo img {
      width: 100%;
      height: auto;
      display: block;
    }

    .empty-state {
      text-align: center;
      padding: 48px 16px;
    }

    @media (max-width: 600px) {
      .cp-detail-header {
        flex-direction: column;
        align-items: stretch;
      }
      .cp-detail-header .btn {
        align-self: flex-start;
      }
    }
  `]
})
export class PortalReceptionDetailComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);
  private toast = inject(ToastService);

  reception: any = null;
  categories: CategoryGroup[] = [];
  loading = true;
  downloading = false;

  readonly statusLabels: Record<string, string> = {
    OK: 'Bon état',
    DAMAGED: 'Endommagé',
    MISSING: 'Manquant',
    NOT_CHECKED: 'Non vérifié'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) {
      this.loading = false;
      return;
    }
    this.portalService.getMyReception(id).subscribe({
      next: (data) => {
        this.reception = data;
        this.categories = this.groupByCategory(data?.items || []);
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.toast.error('Impossible de charger le PV de réception');
      }
    });
  }

  statusIcon(status: string): string {
    switch (status) {
      case 'OK': return '✓';
      case 'DAMAGED': return '✗';
      case 'MISSING': return '!';
      default: return '–';
    }
  }

  downloadPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id || this.downloading) return;
    this.downloading = true;
    this.portalService.downloadReceptionPdf(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `PV-reception-${id.substring(0, 8)}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        this.downloading = false;
      },
      error: () => {
        this.downloading = false;
        this.toast.error('Impossible de télécharger le PDF');
      }
    });
  }

  private groupByCategory(items: any[]): CategoryGroup[] {
    const map = new Map<string, any[]>();
    for (const item of items) {
      const cat = item.category || 'Autres';
      if (!map.has(cat)) map.set(cat, []);
      map.get(cat)!.push(item);
    }
    return Array.from(map.entries()).map(([name, items]) => ({ name, items }));
  }
}
