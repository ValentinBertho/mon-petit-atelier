import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-receptions',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  template: `
    <div class="page-header">
      <div>
        <h1>Mes PV de réception</h1>
        <p class="subtitle">Procès-verbaux d'entrée et de sortie de vos véhicules</p>
      </div>
    </div>

    @if (loading) {
      <app-spinner [center]="true" message="Chargement..."></app-spinner>
    }

    @if (!loading) {
      @if (receptions.length > 0) {
        <div class="cp-reception-list">
          @for (r of receptions; track r.id) {
            <a [routerLink]="['/mon-espace/receptions', r.id]" class="cp-reception-card">
              <div class="cp-rc-top">
                <span class="cp-rc-type-badge" [class.cp-rc-entry]="r.type === 'ENTRY'" [class.cp-rc-exit]="r.type === 'EXIT'">
                  {{ r.type === 'ENTRY' ? 'ENTRÉE' : 'SORTIE' }}
                </span>
                <span class="cp-rc-date">{{ r.performedAt | date:'dd/MM/yyyy à HH:mm' }}</span>
              </div>
              <div class="cp-rc-vehicle">{{ r.vehicleInfo || '—' }}</div>
              <div class="cp-rc-meta">
                @if (r.mileage != null) {
                  <span>{{ r.mileage | number }} km</span>
                }
                @if (r.fuelLevel) {
                  <span>Carburant : {{ r.fuelLevel }}</span>
                }
                @if (r.performedBy) {
                  <span>Par {{ r.performedBy }}</span>
                }
              </div>
              <span class="cp-rc-chevron">
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <polyline points="9 18 15 12 9 6"/>
                </svg>
              </span>
            </a>
          }
        </div>
      } @else {
        <div class="empty-state">
          <div class="empty-state-icon">
            <svg viewBox="0 0 24 24" width="32" height="32" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">
              <path d="M9 11l3 3L22 4"/>
              <path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/>
            </svg>
          </div>
          <h3>Aucun PV de réception</h3>
          <p>Vos procès-verbaux d'entrée et de sortie apparaîtront ici.</p>
        </div>
      }
    }
  `,
  styles: [`
    :host { display: block; }

    .page-header {
      margin-bottom: 24px;
    }
    .page-header h1 {
      margin: 0 0 4px;
      font-size: 1.5rem;
    }
    .subtitle {
      color: var(--text-secondary, #6b7280);
      margin: 0;
      font-size: 0.875rem;
    }

    .cp-reception-list {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }

    .cp-reception-card {
      position: relative;
      display: block;
      padding: 16px 44px 16px 16px;
      background: var(--paper-2, #fff);
      border: 1px solid var(--border, #e5e7eb);
      border-radius: 12px;
      text-decoration: none;
      color: inherit;
      transition: border-color .15s, transform .15s, box-shadow .15s;
    }
    .cp-reception-card:hover {
      border-color: var(--primary, #E8531A);
      box-shadow: 0 2px 8px rgba(0,0,0,0.05);
    }

    .cp-rc-top {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 12px;
      margin-bottom: 8px;
    }
    .cp-rc-type-badge {
      font-size: 0.7rem;
      font-weight: 700;
      letter-spacing: 0.05em;
      padding: 4px 10px;
      border-radius: 6px;
    }
    .cp-rc-entry {
      background: #dcfce7;
      color: #166534;
    }
    .cp-rc-exit {
      background: #dbeafe;
      color: #1e40af;
    }
    .cp-rc-date {
      font-size: 0.825rem;
      color: var(--text-secondary, #6b7280);
    }

    .cp-rc-vehicle {
      font-weight: 600;
      font-size: 0.95rem;
      margin-bottom: 6px;
    }

    .cp-rc-meta {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      font-size: 0.8rem;
      color: var(--text-secondary, #6b7280);
    }

    .cp-rc-chevron {
      position: absolute;
      right: 14px;
      top: 50%;
      transform: translateY(-50%);
      color: var(--text-secondary, #9ca3af);
    }

    .empty-state {
      text-align: center;
      padding: 48px 16px;
      color: var(--text-secondary, #6b7280);
    }
    .empty-state-icon {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      width: 64px;
      height: 64px;
      border-radius: 50%;
      background: var(--paper-2, #f3f4f6);
      color: var(--text-secondary, #9ca3af);
      margin-bottom: 12px;
    }
    .empty-state h3 {
      margin: 0 0 6px;
      font-size: 1.1rem;
      color: var(--text-primary, #111827);
    }
    .empty-state p {
      margin: 0;
      font-size: 0.9rem;
    }
  `]
})
export class PortalReceptionsComponent implements OnInit {
  private portalService = inject(ClientPortalService);

  receptions: any[] = [];
  loading = true;

  ngOnInit(): void {
    this.portalService.getMyReceptions().subscribe({
      next: (data) => { this.receptions = data || []; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }
}
