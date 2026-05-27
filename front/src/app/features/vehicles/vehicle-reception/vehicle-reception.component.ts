import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { VehicleReceptionService } from '../../../core/services/vehicle-reception.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { FileUploadService } from '../../../core/services/file-upload.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

interface ChecklistItem {
  category: string;
  label: string;
  status: 'OK' | 'DAMAGED' | 'MISSING' | 'NOT_CHECKED';
  notes: string;
  photoUrl: string;
  uploading: boolean;
}

interface ChecklistCategory {
  name: string;
  items: ChecklistItem[];
}

@Component({
  selector: 'app-vehicle-reception',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  template: `
    @if (loading) {
      <app-spinner [center]="true" message="Chargement..."></app-spinner>
    }

    @if (!loading) {
      <div class="reception-page">

        <a [routerLink]="['/vehicles', vehicleId]" class="back-link">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <polyline points="15 18 9 12 15 6"/>
          </svg>
          Retour au vehicule
        </a>

        <div class="reception-header">
          <h1>PV de reception</h1>
          @if (vehicleInfo) {
            <p class="vehicle-info-sub">{{ vehicleInfo }}</p>
          }
        </div>

        <!-- Type toggle -->
        <div class="type-toggle">
          <button type="button"
                  class="toggle-btn"
                  [class.active]="receptionType === 'ENTRY'"
                  (click)="receptionType = 'ENTRY'">
            Entree
          </button>
          <button type="button"
                  class="toggle-btn"
                  [class.active]="receptionType === 'EXIT'"
                  (click)="receptionType = 'EXIT'">
            Sortie
          </button>
        </div>

        <!-- Mileage & Fuel -->
        <div class="info-row">
          <div class="info-field">
            <label>Kilometrage</label>
            <input type="number" [(ngModel)]="mileage" placeholder="ex: 85000" class="input">
          </div>
          <div class="info-field">
            <label>Niveau carburant</label>
            <div class="fuel-buttons">
              @for (level of fuelLevels; track level) {
                <button type="button"
                        class="fuel-btn"
                        [class.active]="fuelLevel === level"
                        (click)="fuelLevel = level">
                  {{ level }}
                </button>
              }
            </div>
          </div>
        </div>

        <!-- Performed by -->
        <div class="info-field full-width">
          <label>Realise par</label>
          <input type="text" [(ngModel)]="performedBy" class="input">
        </div>

        <!-- Quick action -->
        <div class="quick-actions">
          <button type="button" class="btn btn-success-outline" (click)="setAllOk()">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="20 6 9 17 4 12"/>
            </svg>
            Tout OK
          </button>
        </div>

        <!-- Checklist -->
        @for (cat of categories; track cat.name) {
          <div class="category-section">
            <h2 class="category-title">{{ cat.name }}</h2>
            <div class="items-grid">
              @for (item of cat.items; track item.label) {
                <div class="checklist-item" [class]="'item-' + item.status.toLowerCase().replace('_', '-')">
                  <div class="item-header">
                    <span class="item-label">{{ item.label }}</span>
                    <div class="status-buttons">
                      <button type="button" class="status-btn ok" [class.active]="item.status === 'OK'"
                              (click)="item.status = 'OK'" title="OK">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round"><polyline points="20 6 9 17 4 12"/></svg>
                      </button>
                      <button type="button" class="status-btn damaged" [class.active]="item.status === 'DAMAGED'"
                              (click)="item.status = 'DAMAGED'" title="Endommage">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                      </button>
                      <button type="button" class="status-btn missing" [class.active]="item.status === 'MISSING'"
                              (click)="item.status = 'MISSING'" title="Manquant">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                      </button>
                      <button type="button" class="status-btn not-checked" [class.active]="item.status === 'NOT_CHECKED'"
                              (click)="item.status = 'NOT_CHECKED'" title="Non verifie">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="5" y1="12" x2="19" y2="12"/></svg>
                      </button>
                    </div>
                  </div>
                  @if (item.status === 'DAMAGED' || item.status === 'MISSING') {
                    <div class="item-details">
                      <input type="text" [(ngModel)]="item.notes" placeholder="Remarque..." class="input input-sm">
                      <div class="photo-actions">
                        @if (item.photoUrl) {
                          <img [src]="item.photoUrl" alt="Photo" class="item-photo-thumb">
                        }
                        <label class="btn-photo" [class.uploading]="item.uploading">
                          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/>
                          </svg>
                          {{ item.uploading ? 'Envoi...' : 'Photo' }}
                          <input type="file" accept="image/*" capture="environment"
                                 (change)="uploadPhoto(item, $event)" hidden>
                        </label>
                      </div>
                    </div>
                  }
                </div>
              }
            </div>
          </div>
        }

        <!-- Notes -->
        <div class="info-field full-width">
          <label>Notes generales</label>
          <textarea [(ngModel)]="notes" rows="3" class="input" placeholder="Remarques supplementaires..."></textarea>
        </div>

        <!-- Submit -->
        <div class="submit-row">
          <button type="button" class="btn btn-primary btn-lg" (click)="submit()" [disabled]="submitting">
            @if (submitting) {
              <span class="btn-spinner"></span>
            }
            Enregistrer le PV
          </button>
        </div>

      </div>
    }
  `,
  styles: [`
    .reception-page {
      max-width: min(800px, 100% - 32px);
      margin: 0 auto;
      padding: 16px 0 80px;
    }

    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      color: var(--ink-3);
      text-decoration: none;
      font-size: 0.875rem;
      margin-bottom: 12px;
      &:hover { color: var(--ink-1); }
    }

    .reception-header {
      margin-bottom: 20px;
      h1 { font-size: 1.5rem; font-weight: 700; margin: 0 0 4px; }
      .vehicle-info-sub { color: var(--ink-3); font-size: 0.875rem; margin: 0; }
    }

    .type-toggle {
      display: flex;
      gap: 0;
      margin-bottom: 20px;
      border-radius: 10px;
      overflow: hidden;
      border: 1.5px solid var(--border);
      width: fit-content;
    }

    .toggle-btn {
      padding: 8px 24px;
      border: none;
      background: var(--paper-1);
      color: var(--ink-2);
      font-weight: 600;
      font-size: 0.875rem;
      cursor: pointer;
      transition: all 0.15s;
      &.active {
        background: var(--primary);
        color: #fff;
      }
    }

    .info-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 16px;
      margin-bottom: 16px;
    }

    .info-field {
      display: flex;
      flex-direction: column;
      gap: 6px;
      margin-bottom: 12px;
      label { font-size: 0.8125rem; font-weight: 600; color: var(--ink-2); }
    }

    .full-width { width: 100%; }

    .input {
      padding: 8px 12px;
      border: 1.5px solid var(--border);
      border-radius: 8px;
      font-size: 0.875rem;
      background: var(--paper-1);
      color: var(--ink-1);
      width: 100%;
      box-sizing: border-box;
      &:focus { outline: none; border-color: var(--primary); }
    }

    .input-sm { padding: 6px 10px; font-size: 0.8125rem; }

    textarea.input { resize: vertical; font-family: inherit; }

    .fuel-buttons {
      display: flex;
      gap: 0;
      border-radius: 8px;
      overflow: hidden;
      border: 1.5px solid var(--border);
    }

    .fuel-btn {
      flex: 1;
      padding: 8px 0;
      border: none;
      border-right: 1px solid var(--border);
      background: var(--paper-1);
      color: var(--ink-2);
      font-weight: 600;
      font-size: 0.8125rem;
      cursor: pointer;
      transition: all 0.15s;
      &:last-child { border-right: none; }
      &.active {
        background: var(--primary);
        color: #fff;
      }
    }

    .quick-actions {
      margin-bottom: 20px;
    }

    .btn-success-outline {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 8px 16px;
      border: 1.5px solid #22c55e;
      background: transparent;
      color: #22c55e;
      border-radius: 8px;
      font-weight: 600;
      font-size: 0.875rem;
      cursor: pointer;
      transition: all 0.15s;
      &:hover { background: #22c55e; color: #fff; }
    }

    .category-section {
      margin-bottom: 24px;
    }

    .category-title {
      font-size: 1rem;
      font-weight: 700;
      color: var(--ink-1);
      margin: 0 0 10px;
      padding-bottom: 6px;
      border-bottom: 2px solid var(--border);
    }

    .items-grid {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .checklist-item {
      padding: 10px 12px;
      border-radius: 8px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      transition: border-color 0.15s, background 0.15s;
    }

    .item-ok { border-left: 3px solid #22c55e; }
    .item-damaged { border-left: 3px solid #f59e0b; background: #fefce8; }
    .item-missing { border-left: 3px solid #ef4444; background: #fef2f2; }
    .item-not-checked { border-left: 3px solid #9ca3af; }

    .item-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
    }

    .item-label {
      font-size: 0.875rem;
      font-weight: 500;
      color: var(--ink-1);
    }

    .status-buttons {
      display: flex;
      gap: 4px;
      flex-shrink: 0;
    }

    .status-btn {
      width: 30px;
      height: 30px;
      border-radius: 6px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: all 0.15s;
      color: var(--ink-3);

      &.ok.active { background: #22c55e; border-color: #22c55e; color: #fff; }
      &.damaged.active { background: #f59e0b; border-color: #f59e0b; color: #fff; }
      &.missing.active { background: #ef4444; border-color: #ef4444; color: #fff; }
      &.not-checked.active { background: #9ca3af; border-color: #9ca3af; color: #fff; }
    }

    .item-details {
      margin-top: 8px;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .photo-actions {
      display: flex;
      align-items: center;
      gap: 8px;
    }

    .item-photo-thumb {
      width: 48px;
      height: 48px;
      border-radius: 6px;
      object-fit: cover;
      border: 1px solid var(--border);
    }

    .btn-photo {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      padding: 6px 12px;
      border: 1.5px solid var(--border);
      border-radius: 6px;
      background: var(--paper-1);
      color: var(--ink-2);
      font-size: 0.8125rem;
      font-weight: 500;
      cursor: pointer;
      transition: all 0.15s;
      &:hover { border-color: var(--primary); color: var(--primary); }
      &.uploading { opacity: 0.6; pointer-events: none; }
    }

    .submit-row {
      margin-top: 24px;
      display: flex;
      justify-content: center;
    }

    .btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      border: none;
      border-radius: 10px;
      font-weight: 600;
      cursor: pointer;
      transition: all 0.15s;
      &:disabled { opacity: 0.6; cursor: not-allowed; }
    }

    .btn-primary {
      background: var(--primary);
      color: #fff;
      &:hover:not(:disabled) { filter: brightness(1.1); }
    }

    .btn-lg {
      padding: 12px 32px;
      font-size: 1rem;
    }

    .btn-spinner {
      width: 16px;
      height: 16px;
      border: 2px solid rgba(255,255,255,0.3);
      border-top-color: #fff;
      border-radius: 50%;
      animation: spin 0.6s linear infinite;
    }

    @keyframes spin { to { transform: rotate(360deg); } }

    @media (max-width: 640px) {
      .info-row { grid-template-columns: 1fr; }
      .reception-page { padding: 12px 0 80px; }
    }
  `]
})
export class VehicleReceptionComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private receptionService = inject(VehicleReceptionService);
  private vehicleService = inject(VehicleService);
  private fileUploadService = inject(FileUploadService);
  private authService = inject(AuthService);
  private toast = inject(ToastService);

  loading = true;
  submitting = false;
  vehicleId = '';
  repairOrderId: string | null = null;
  vehicleInfo = '';
  clientId = '';
  garageId = '';

  receptionType: 'ENTRY' | 'EXIT' = 'ENTRY';
  mileage: number | null = null;
  fuelLevel = '';
  performedBy = '';
  notes = '';

  fuelLevels = ['E', '1/4', '1/2', '3/4', 'F'];

  categories: ChecklistCategory[] = [
    {
      name: 'Exterieur',
      items: [
        { category: 'EXTERIEUR', label: 'Pare-chocs AV', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Pare-chocs AR', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Aile AV G', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Aile AV D', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Aile AR G', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Aile AR D', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Capot', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EXTERIEUR', label: 'Coffre', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
      ]
    },
    {
      name: 'Vitrages',
      items: [
        { category: 'VITRAGES', label: 'Pare-brise', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'VITRAGES', label: 'Lunette AR', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'VITRAGES', label: 'Retroviseur G', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'VITRAGES', label: 'Retroviseur D', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
      ]
    },
    {
      name: 'Pneumatiques',
      items: [
        { category: 'PNEUMATIQUES', label: 'Pneu AV G', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'PNEUMATIQUES', label: 'Pneu AV D', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'PNEUMATIQUES', label: 'Pneu AR G', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'PNEUMATIQUES', label: 'Pneu AR D', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'PNEUMATIQUES', label: 'Roue de secours', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
      ]
    },
    {
      name: 'Interieur',
      items: [
        { category: 'INTERIEUR', label: 'Sieges', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'INTERIEUR', label: 'Moquettes', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'INTERIEUR', label: 'Tableau de bord', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'INTERIEUR', label: 'Volant', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
      ]
    },
    {
      name: 'Equipements',
      items: [
        { category: 'EQUIPEMENTS', label: 'Gilet securite', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EQUIPEMENTS', label: 'Triangle', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EQUIPEMENTS', label: 'Cric', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
        { category: 'EQUIPEMENTS', label: 'Carte grise', status: 'NOT_CHECKED', notes: '', photoUrl: '', uploading: false },
      ]
    }
  ];

  ngOnInit(): void {
    this.vehicleId = this.route.snapshot.paramMap.get('id') || '';
    this.repairOrderId = this.route.snapshot.queryParamMap.get('repairOrderId');
    this.garageId = this.authService.getGarageId() || '';

    const user = this.authService.getCurrentUser();
    if (user) {
      this.performedBy = `${user.firstName || ''} ${user.lastName || ''}`.trim();
    }

    if (!this.vehicleId || !this.garageId) {
      this.loading = false;
      return;
    }

    this.vehicleService.getVehicle(this.garageId, this.vehicleId).subscribe({
      next: (vehicle) => {
        this.vehicleInfo = [vehicle.registrationNumber, vehicle.brand, vehicle.model].filter(Boolean).join(' ');
        this.clientId = vehicle.clientId || '';
        this.mileage = vehicle.mileage || null;
        this.loading = false;
      },
      error: () => {
        this.toast.error('Impossible de charger le vehicule.');
        this.loading = false;
      }
    });
  }

  setAllOk(): void {
    for (const cat of this.categories) {
      for (const item of cat.items) {
        item.status = 'OK';
      }
    }
  }

  uploadPhoto(item: ChecklistItem, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input?.files?.[0];
    if (!file) return;

    item.uploading = true;
    this.fileUploadService.upload(file).subscribe({
      next: (url) => {
        item.photoUrl = url;
        item.uploading = false;
      },
      error: () => {
        this.toast.error('Erreur lors de l\'envoi de la photo.');
        item.uploading = false;
      }
    });
  }

  submit(): void {
    if (!this.clientId) {
      this.toast.error('Client introuvable pour ce vehicule.');
      return;
    }

    this.submitting = true;

    const allItems: any[] = [];
    for (const cat of this.categories) {
      for (const item of cat.items) {
        allItems.push({
          category: item.category,
          label: item.label,
          status: item.status,
          notes: item.notes || null,
          photoUrl: item.photoUrl || null
        });
      }
    }

    const payload = {
      vehicleId: this.vehicleId,
      clientId: this.clientId,
      repairOrderId: this.repairOrderId || null,
      type: this.receptionType,
      mileage: this.mileage,
      fuelLevel: this.fuelLevel || null,
      notes: this.notes || null,
      performedBy: this.performedBy || null,
      items: allItems
    };

    this.receptionService.create(this.garageId, payload).subscribe({
      next: () => {
        this.toast.success('PV de reception enregistre.');
        this.router.navigate(['/vehicles', this.vehicleId]);
      },
      error: () => {
        this.toast.error('Erreur lors de l\'enregistrement.');
        this.submitting = false;
      }
    });
  }
}
