import { Component, OnInit, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { VehicleReceptionService } from '../../../core/services/vehicle-reception.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

type ItemStatus = 'OK' | 'DAMAGED' | 'MISSING' | 'NOT_CHECKED';

interface ReceptionItem {
  id?: string;
  category: string;
  label: string;
  status: ItemStatus;
  notes?: string | null;
  photoUrl?: string | null;
}

interface Reception {
  id: string;
  vehicleId: string;
  clientId: string;
  repairOrderId?: string | null;
  type: 'ENTRY' | 'EXIT';
  mileage?: number | null;
  fuelLevel?: string | null;
  notes?: string | null;
  performedBy?: string | null;
  createdAt: string;
  items: ReceptionItem[];
  vehicleRegistrationNumber?: string | null;
  vehicleBrand?: string | null;
  vehicleModel?: string | null;
}

interface CategoryGroup {
  name: string;
  items: ReceptionItem[];
}

@Component({
  selector: 'app-vehicle-reception-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  template: `
    @if (loading) {
      <app-spinner [center]="true" message="Chargement..."></app-spinner>
    }

    @if (!loading && !reception) {
      <div class="error-state">
        <p>PV de réception introuvable.</p>
        <a [routerLink]="['/vehicles', vehicleId]" class="btn btn-ghost">Retour au véhicule</a>
      </div>
    }

    @if (!loading && reception) {
      <div class="page">

        <a [routerLink]="['/vehicles', vehicleId]" class="back-link">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <polyline points="15 18 9 12 15 6"/>
          </svg>
          Véhicule
        </a>

        <!-- Header -->
        <div class="header-card">
          <div class="header-main">
            <div class="header-titles">
              <h1 class="page-title">PV de réception</h1>
              <div class="header-meta">
                <span class="meta-date">{{ formatDateTime(reception.createdAt) }}</span>
                @if (reception.performedBy) {
                  <span class="meta-sep">·</span>
                  <span>Par {{ reception.performedBy }}</span>
                }
              </div>
            </div>
            <span class="type-badge" [class.type-entry]="reception.type === 'ENTRY'" [class.type-exit]="reception.type === 'EXIT'">
              {{ reception.type === 'ENTRY' ? 'Entrée' : 'Sortie' }}
            </span>
          </div>

          <div class="header-actions">
            <button type="button" class="btn btn-primary" (click)="downloadPdf()" [disabled]="downloadingPdf">
              @if (downloadingPdf) {
                <span class="btn-spinner"></span>
              } @else {
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>
                </svg>
              }
              Télécharger PDF
            </button>
            <a [routerLink]="['/vehicles', vehicleId, 'reception']" class="btn btn-secondary">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/>
              </svg>
              Nouveau PV
            </a>
            <button type="button" class="btn btn-danger" (click)="deleteReception()" [disabled]="deleting">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <polyline points="3 6 5 6 21 6"/><path d="M19 6l-2 14a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/>
              </svg>
              Supprimer
            </button>
          </div>
        </div>

        <!-- 2-column layout -->
        <div class="layout-grid">

          <!-- Sidebar -->
          <aside class="sidebar">
            <!-- Vehicle card -->
            <div class="card">
              <h3 class="card-title">Véhicule</h3>
              <div class="info-list">
                <div class="info-row">
                  <span class="info-key">Plaque</span>
                  <span class="info-val mono">{{ reception.vehicleRegistrationNumber || '—' }}</span>
                </div>
                <div class="info-row">
                  <span class="info-key">Modèle</span>
                  <span class="info-val">{{ vehicleModelLabel() }}</span>
                </div>
              </div>
            </div>

            <!-- Reception infos (aucune pour un vélo : ni kilométrage ni carburant) -->
            @if (reception.mileage != null || reception.fuelLevel) {
            <div class="card">
              <h3 class="card-title">Infos relevées</h3>
              <div class="chips-row">
                <div class="chip">
                  <span class="chip-label">Kilométrage</span>
                  <span class="chip-value">{{ reception.mileage != null ? (reception.mileage.toLocaleString('fr-FR') + ' km') : '—' }}</span>
                </div>
                <div class="chip">
                  <span class="chip-label">Carburant</span>
                  <span class="chip-value">{{ reception.fuelLevel || '—' }}</span>
                </div>
              </div>
            </div>
            }

            <!-- Linked OR -->
            @if (reception.repairOrderId) {
              <a [routerLink]="['/repair-orders', reception.repairOrderId]" class="card link-card">
                <div class="link-card-content">
                  <span class="link-card-eyebrow">Lié à</span>
                  <span class="link-card-title">Ordre de réparation</span>
                </div>
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <polyline points="9 18 15 12 9 6"/>
                </svg>
              </a>
            }

            <!-- Notes -->
            @if (reception.notes) {
              <div class="card">
                <h3 class="card-title">Notes générales</h3>
                <p class="notes-text">{{ reception.notes }}</p>
              </div>
            }
          </aside>

          <!-- Main column -->
          <section class="main-col">

            <!-- Summary -->
            <div class="card">
              <h3 class="card-title">Récapitulatif</h3>
              <div class="summary-counters">
                <div class="summary-card summary-ok">
                  <span class="summary-num">{{ countByStatus('OK') }}</span>
                  <span class="summary-label">OK</span>
                </div>
                <div class="summary-card summary-damaged">
                  <span class="summary-num">{{ countByStatus('DAMAGED') }}</span>
                  <span class="summary-label">Endommagé</span>
                </div>
                <div class="summary-card summary-missing">
                  <span class="summary-num">{{ countByStatus('MISSING') }}</span>
                  <span class="summary-label">Manquant</span>
                </div>
                <div class="summary-card summary-nv">
                  <span class="summary-num">{{ countByStatus('NOT_CHECKED') }}</span>
                  <span class="summary-label">Non vérifié</span>
                </div>
              </div>
            </div>

            <!-- Checklist by category -->
            @for (cat of categoryGroups; track cat.name) {
              <div class="card category-card">
                <h3 class="card-title">{{ categoryLabel(cat.name) }}</h3>
                <div class="items-list">
                  @for (item of cat.items; track $index) {
                    <div class="checklist-item" [class]="'item-' + item.status.toLowerCase().replace('_', '-')">
                      <div class="item-row">
                        <span class="status-icon" [class]="'icon-' + item.status.toLowerCase().replace('_', '-')" [attr.aria-label]="statusLabel(item.status)">
                          @switch (item.status) {
                            @case ('OK') {
                              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                            }
                            @case ('DAMAGED') {
                              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                            }
                            @case ('MISSING') {
                              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                            }
                            @case ('NOT_CHECKED') {
                              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><line x1="5" y1="12" x2="19" y2="12"/></svg>
                            }
                          }
                        </span>
                        <div class="item-content">
                          <div class="item-label">{{ item.label }}</div>
                          @if (item.notes) {
                            <div class="item-notes">{{ item.notes }}</div>
                          }
                        </div>
                        @if (item.photoUrl) {
                          <button type="button" class="thumb-btn" (click)="openLightbox(item.photoUrl!)" [attr.aria-label]="'Agrandir la photo de ' + item.label">
                            <img [src]="item.photoUrl" alt="Photo de {{ item.label }}" class="thumb-img">
                          </button>
                        }
                      </div>
                    </div>
                  }
                </div>
              </div>
            }

          </section>
        </div>

      </div>
    }

    <!-- Lightbox -->
    @if (lightboxUrl) {
      <div class="lightbox" (click)="closeLightbox()">
        <button type="button" class="lightbox-close" (click)="closeLightbox(); $event.stopPropagation()" aria-label="Fermer">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>
          </svg>
        </button>
        <img [src]="lightboxUrl" alt="Photo" class="lightbox-img" (click)="$event.stopPropagation()">
      </div>
    }
  `,
  styles: [`
    .page {
      max-width: min(1100px, 100% - 32px);
      margin: 0 auto;
      padding: 12px 16px 80px;
      display: flex;
      flex-direction: column;
      gap: 16px;
    }

    .error-state {
      max-width: 480px;
      margin: 60px auto;
      text-align: center;
      color: var(--ink-3);
      p { margin-bottom: 16px; }
    }

    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      font-size: 13px;
      color: var(--ink-3);
      text-decoration: none;
      &:hover { color: var(--ink-1); }
    }

    .card {
      background: var(--paper-1);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 16px 18px;
    }

    .card-title {
      margin: 0 0 12px;
      font-size: 0.875rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--ink-3);
    }

    /* Header */
    .header-card {
      background: var(--paper-1);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 18px 20px;
      display: flex;
      flex-direction: column;
      gap: 16px;
    }

    .header-main {
      display: flex;
      align-items: flex-start;
      justify-content: space-between;
      gap: 16px;
      flex-wrap: wrap;
    }

    .header-titles { min-width: 0; }

    .page-title {
      margin: 0;
      font-size: 1.5rem;
      font-weight: 700;
      color: var(--ink-1);
    }

    .header-meta {
      margin-top: 4px;
      display: flex;
      align-items: center;
      gap: 6px;
      flex-wrap: wrap;
      font-size: 0.875rem;
      color: var(--ink-3);
    }

    .meta-sep { color: var(--ink-4); }

    .type-badge {
      padding: 6px 14px;
      border-radius: 999px;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.06em;
    }

    .type-entry { background: #dbeafe; color: #1e3a8a; }
    .type-exit { background: #ffedd5; color: #c2410c; }

    .header-actions {
      display: flex;
      gap: 8px;
      flex-wrap: wrap;
    }

    .btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 6px;
      padding: 9px 14px;
      min-height: 38px;
      border: 1px solid var(--border);
      border-radius: 8px;
      font-size: 0.875rem;
      font-weight: 600;
      cursor: pointer;
      background: var(--paper-1);
      color: var(--ink-1);
      text-decoration: none;
      transition: all 0.15s;
      &:disabled { opacity: 0.5; cursor: not-allowed; }
      &:hover:not(:disabled) { background: var(--paper-2, #f5f5f5); }
    }

    .btn-primary {
      background: var(--primary);
      color: #fff;
      border-color: var(--primary);
      &:hover:not(:disabled) { background: var(--primary); filter: brightness(1.08); }
    }

    .btn-secondary {
      background: var(--paper-2, #f3f4f6);
      color: var(--ink-1);
    }

    .btn-danger {
      background: transparent;
      color: #dc2626;
      border-color: #fecaca;
      &:hover:not(:disabled) { background: #fef2f2; }
    }

    .btn-ghost {
      background: transparent;
      border-color: var(--border);
      color: var(--ink-2);
    }

    .btn-spinner {
      width: 14px;
      height: 14px;
      border: 2px solid rgba(255,255,255,0.4);
      border-top-color: #fff;
      border-radius: 50%;
      animation: spin 0.6s linear infinite;
    }

    @keyframes spin { to { transform: rotate(360deg); } }

    /* Grid layout */
    .layout-grid {
      display: grid;
      grid-template-columns: 320px 1fr;
      gap: 16px;
      align-items: start;
    }

    .sidebar, .main-col {
      display: flex;
      flex-direction: column;
      gap: 16px;
      min-width: 0;
    }

    @media (max-width: 880px) {
      .layout-grid { grid-template-columns: 1fr; }
    }

    /* Info */
    .info-list {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .info-row {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      font-size: 0.875rem;
    }

    .info-key { color: var(--ink-3); }
    .info-val { color: var(--ink-1); font-weight: 600; text-align: right; }
    .mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }

    .chips-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 8px;
    }

    .chip {
      display: flex;
      flex-direction: column;
      gap: 2px;
      padding: 10px 12px;
      background: var(--paper-2, #f5f5f5);
      border-radius: 10px;
    }

    .chip-label {
      font-size: 0.6875rem;
      color: var(--ink-3);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      font-weight: 600;
    }

    .chip-value {
      font-size: 0.9375rem;
      font-weight: 700;
      color: var(--ink-1);
    }

    /* Link card */
    .link-card {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      text-decoration: none;
      color: inherit;
      cursor: pointer;
      transition: border-color 0.15s, background 0.15s;
      &:hover {
        border-color: var(--primary);
        background: var(--paper-2, #f5f5f5);
      }
    }

    .link-card-content {
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .link-card-eyebrow {
      font-size: 0.6875rem;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--ink-3);
      font-weight: 600;
    }

    .link-card-title {
      font-size: 0.9375rem;
      font-weight: 600;
      color: var(--ink-1);
    }

    .notes-text {
      margin: 0;
      font-size: 0.875rem;
      color: var(--ink-2);
      line-height: 1.5;
      white-space: pre-wrap;
    }

    /* Summary */
    .summary-counters {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 8px;
    }

    .summary-card {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 12px 6px;
      border-radius: 10px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      text-align: center;
    }

    .summary-ok { border-color: #22c55e; background: #f0fdf4; }
    .summary-damaged { border-color: #f59e0b; background: #fffbeb; }
    .summary-missing { border-color: #ef4444; background: #fef2f2; }
    .summary-nv { border-color: #9ca3af; background: #f9fafb; }

    .summary-num {
      font-size: 1.5rem;
      font-weight: 800;
      line-height: 1;
      color: var(--ink-1);
    }

    .summary-label {
      margin-top: 4px;
      font-size: 0.6875rem;
      font-weight: 600;
      color: var(--ink-2);
    }

    /* Checklist */
    .items-list {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .checklist-item {
      padding: 10px 12px;
      border-radius: 8px;
      border: 1px solid var(--border);
      background: var(--paper-0, #fff);
    }

    .item-ok { border-left: 3px solid #22c55e; }
    .item-damaged { border-left: 3px solid #f59e0b; background: #fefce8; }
    .item-missing { border-left: 3px solid #ef4444; background: #fef2f2; }
    .item-not-checked { border-left: 3px solid #9ca3af; }

    .item-row {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .status-icon {
      width: 28px;
      height: 28px;
      border-radius: 50%;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
      color: #fff;
    }

    .icon-ok { background: #22c55e; }
    .icon-damaged { background: #f59e0b; }
    .icon-missing { background: #ef4444; }
    .icon-not-checked { background: #9ca3af; }

    .item-content {
      flex: 1;
      min-width: 0;
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .item-label {
      font-size: 0.9375rem;
      font-weight: 500;
      color: var(--ink-1);
    }

    .item-notes {
      font-size: 0.8125rem;
      color: var(--ink-3);
      font-style: italic;
    }

    .thumb-btn {
      flex-shrink: 0;
      width: 44px;
      height: 44px;
      padding: 0;
      border: 1px solid var(--border);
      border-radius: 6px;
      background: transparent;
      cursor: pointer;
      overflow: hidden;
      &:hover { border-color: var(--primary); }
    }

    .thumb-img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }

    /* Lightbox */
    .lightbox {
      position: fixed;
      inset: 0;
      z-index: 1000;
      background: rgba(0, 0, 0, 0.85);
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
      cursor: zoom-out;
    }

    .lightbox-img {
      max-width: 100%;
      max-height: 100%;
      object-fit: contain;
      border-radius: 8px;
      cursor: default;
    }

    .lightbox-close {
      position: fixed;
      top: 16px;
      right: 16px;
      width: 44px;
      height: 44px;
      border-radius: 50%;
      border: none;
      background: rgba(255,255,255,0.15);
      color: #fff;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      &:hover { background: rgba(255,255,255,0.25); }
    }
  `]
})
export class VehicleReceptionDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private receptionService = inject(VehicleReceptionService);
  private authService = inject(AuthService);
  private toast = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  loading = true;
  reception: Reception | null = null;
  vehicleId = '';
  receptionId = '';
  garageId = '';
  downloadingPdf = false;
  deleting = false;
  lightboxUrl: string | null = null;

  categoryGroups: CategoryGroup[] = [];

  private readonly categoryOrder = ['EXTERIEUR', 'VITRAGES', 'PNEUMATIQUES', 'INTERIEUR', 'EQUIPEMENTS'];
  private readonly categoryLabels: Record<string, string> = {
    EXTERIEUR: 'Extérieur',
    VITRAGES: 'Vitrages',
    PNEUMATIQUES: 'Pneumatiques',
    INTERIEUR: 'Intérieur',
    EQUIPEMENTS: 'Équipements',
  };

  ngOnInit(): void {
    this.vehicleId = this.route.snapshot.paramMap.get('vehicleId') || '';
    this.receptionId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';

    if (!this.receptionId || !this.garageId) {
      this.loading = false;
      return;
    }

    this.receptionService.get(this.garageId, this.receptionId).subscribe({
      next: (data: Reception) => {
        this.reception = data;
        this.groupItems();
        this.loading = false;
      },
      error: () => {
        this.toast.error('Impossible de charger le PV de réception.');
        this.loading = false;
      }
    });
  }

  private groupItems(): void {
    if (!this.reception) return;
    const map = new Map<string, ReceptionItem[]>();
    for (const item of this.reception.items || []) {
      const cat = item.category || 'AUTRE';
      if (!map.has(cat)) map.set(cat, []);
      map.get(cat)!.push(item);
    }
    const known = this.categoryOrder
      .filter(c => map.has(c))
      .map(c => ({ name: c, items: map.get(c)! }));
    const others = Array.from(map.keys())
      .filter(c => !this.categoryOrder.includes(c))
      .map(c => ({ name: c, items: map.get(c)! }));
    this.categoryGroups = [...known, ...others];
  }

  countByStatus(status: ItemStatus): number {
    if (!this.reception) return 0;
    return (this.reception.items || []).filter(i => i.status === status).length;
  }

  statusLabel(status: ItemStatus): string {
    switch (status) {
      case 'OK': return 'OK';
      case 'DAMAGED': return 'Endommagé';
      case 'MISSING': return 'Manquant';
      case 'NOT_CHECKED': return 'Non vérifié';
    }
  }

  categoryLabel(name: string): string {
    return this.categoryLabels[name] || name;
  }

  vehicleModelLabel(): string {
    if (!this.reception) return '—';
    const parts = [this.reception.vehicleBrand, this.reception.vehicleModel].filter(Boolean);
    return parts.length ? parts.join(' ') : '—';
  }

  formatDateTime(dateStr: string): string {
    if (!dateStr) return '—';
    return new Date(dateStr).toLocaleString('fr-FR', {
      day: '2-digit', month: 'long', year: 'numeric',
      hour: '2-digit', minute: '2-digit'
    });
  }

  downloadPdf(): void {
    if (!this.reception) return;
    this.downloadingPdf = true;
    this.receptionService.downloadPdf(this.garageId, this.reception.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        const dateLabel = new Date(this.reception!.createdAt).toISOString().split('T')[0];
        const typeLabel = this.reception!.type === 'ENTRY' ? 'entree' : 'sortie';
        a.download = `PV-${typeLabel}-${dateLabel}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        this.toast.success('PDF téléchargé.');
        this.downloadingPdf = false;
      },
      error: () => {
        this.toast.error('Erreur lors du téléchargement du PDF.');
        this.downloadingPdf = false;
      }
    });
  }

  async deleteReception(): Promise<void> {
    if (!this.reception) return;
    const ok = await this.confirmService.confirm({
      title: 'Supprimer le PV de réception',
      message: 'Cette action est définitive. Voulez-vous continuer ?',
      confirmLabel: 'Supprimer',
      danger: true
    });
    if (!ok) return;

    this.deleting = true;
    this.receptionService.delete(this.garageId, this.reception.id).subscribe({
      next: () => {
        this.toast.success('PV supprimé.');
        this.router.navigate(['/vehicles', this.vehicleId]);
      },
      error: () => {
        this.toast.error('Erreur lors de la suppression.');
        this.deleting = false;
      }
    });
  }

  openLightbox(url: string): void {
    this.lightboxUrl = url;
  }

  closeLightbox(): void {
    this.lightboxUrl = null;
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.lightboxUrl) this.closeLightbox();
  }
}
