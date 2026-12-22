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

type ItemStatus = 'OK' | 'DAMAGED' | 'MISSING' | 'NOT_CHECKED';

interface ChecklistItem {
  category: string;
  label: string;
  status: ItemStatus;
  notes: string;
  photoUrl: string;
  uploading: boolean;
}

interface ChecklistCategory {
  name: string;
  expanded: boolean;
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

        <!-- Sticky header with progress -->
        <div class="sticky-header">
          <a [routerLink]="['/vehicles', vehicleId]" class="back-link">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <polyline points="15 18 9 12 15 6"/>
            </svg>
            Retour
          </a>

          <div class="step-indicator">
            <span class="step-label">Étape {{ currentStep }} sur 3 — {{ stepTitle() }}</span>
            @if (vehicleInfo) {
              <span class="vehicle-info-sub">{{ vehicleInfo }}</span>
            }
          </div>

          <div class="progress-bar">
            <div class="progress-fill" [style.width.%]="(currentStep / 3) * 100"></div>
          </div>
        </div>

        <!-- STEP 1: Infos rapides -->
        @if (currentStep === 1) {
          <div class="step-content">

            <div class="field-group">
              <label class="field-label">Type</label>
              <div class="type-toggle">
                <button type="button"
                        class="toggle-btn"
                        [class.active]="receptionType === 'ENTRY'"
                        (click)="receptionType = 'ENTRY'">
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <polyline points="13 17 18 12 13 7"/><polyline points="6 17 11 12 6 7"/>
                  </svg>
                  Entrée
                </button>
                <button type="button"
                        class="toggle-btn"
                        [class.active]="receptionType === 'EXIT'"
                        (click)="receptionType = 'EXIT'">
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <polyline points="11 17 6 12 11 7"/><polyline points="18 17 13 12 18 7"/>
                  </svg>
                  Sortie
                </button>
              </div>
            </div>

            @if (!isBike) {
              <div class="field-group">
                <label class="field-label" for="mileage-input">Kilométrage</label>
                <input id="mileage-input" type="number" inputmode="numeric" [(ngModel)]="mileage" placeholder="ex: 85000" class="input input-lg">
              </div>

              <div class="field-group">
                <label class="field-label">Niveau carburant</label>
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
            }

            <div class="field-group">
              <label class="field-label" for="performed-by-input">Réalisé par</label>
              <input id="performed-by-input" type="text" [(ngModel)]="performedBy" class="input input-lg">
            </div>

          </div>
        }

        <!-- STEP 2: Inspection rapide -->
        @if (currentStep === 2) {
          <div class="step-content">

            <div class="counter-bar">
              <div class="counter-chip counter-ok">
                <span class="counter-num">{{ countByStatus('OK') }}</span>
                <span class="counter-text">OK</span>
              </div>
              <div class="counter-chip counter-warn">
                <span class="counter-num">{{ countToReview() }}</span>
                <span class="counter-text">À vérifier</span>
              </div>
              <button type="button" class="btn-reset-ok" (click)="setAllOk()">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <polyline points="20 6 9 17 4 12"/>
                </svg>
                Tout OK
              </button>
            </div>

            @for (cat of categories; track cat.name) {
              <div class="category-section" [class.collapsed]="!cat.expanded">
                <button type="button" class="category-header" (click)="cat.expanded = !cat.expanded">
                  <span class="category-title">{{ cat.name }}</span>
                  <span class="category-badge" [class.has-issue]="categoryIssueCount(cat) > 0">
                    @if (categoryIssueCount(cat) > 0) {
                      {{ categoryIssueCount(cat) }} à vérifier
                    } @else {
                      OK
                    }
                  </span>
                  <svg class="chevron" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <polyline points="6 9 12 15 18 9"/>
                  </svg>
                </button>

                @if (cat.expanded) {
                  <div class="items-grid">
                    @for (item of cat.items; track item.label) {
                      <div class="checklist-item" [class]="'item-' + item.status.toLowerCase().replace('_', '-')">
                        <div class="item-header">
                          <span class="item-label">{{ item.label }}</span>
                          <div class="status-pills">
                            <button type="button" class="status-pill ok" [class.active]="item.status === 'OK'"
                                    (click)="item.status = 'OK'" aria-label="OK">
                              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round"><polyline points="20 6 9 17 4 12"/></svg>
                            </button>
                            <button type="button" class="status-pill damaged" [class.active]="item.status === 'DAMAGED'"
                                    (click)="item.status = 'DAMAGED'" aria-label="Endommagé">
                              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                            </button>
                            <button type="button" class="status-pill missing" [class.active]="item.status === 'MISSING'"
                                    (click)="item.status = 'MISSING'" aria-label="Manquant">
                              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                            </button>
                            <button type="button" class="status-pill not-checked" [class.active]="item.status === 'NOT_CHECKED'"
                                    (click)="item.status = 'NOT_CHECKED'" aria-label="Non vérifié">
                              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"><line x1="5" y1="12" x2="19" y2="12"/></svg>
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
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                  <rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/>
                                </svg>
                                {{ item.uploading ? 'Envoi...' : (item.photoUrl ? 'Changer' : 'Photo') }}
                                <input type="file" accept="image/*" capture="environment"
                                       (change)="uploadPhoto(item, $event)" hidden>
                              </label>
                            </div>
                          </div>
                        }
                      </div>
                    }
                  </div>
                }
              </div>
            }
          </div>
        }

        <!-- STEP 3: Validation -->
        @if (currentStep === 3) {
          <div class="step-content">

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

            <div class="recap-block">
              <h3 class="recap-title">Récapitulatif rapide</h3>
              <div class="recap-list">
                <div class="recap-row">
                  <span class="recap-key">Type</span>
                  <span class="recap-val">{{ receptionType === 'ENTRY' ? 'Entrée' : 'Sortie' }}</span>
                </div>
                @if (!isBike) {
                  <div class="recap-row">
                    <span class="recap-key">Kilométrage</span>
                    <span class="recap-val">{{ mileage ? mileage + ' km' : '—' }}</span>
                  </div>
                  <div class="recap-row">
                    <span class="recap-key">Carburant</span>
                    <span class="recap-val">{{ fuelLevel || '—' }}</span>
                  </div>
                }
                <div class="recap-row">
                  <span class="recap-key">Réalisé par</span>
                  <span class="recap-val">{{ performedBy || '—' }}</span>
                </div>
              </div>
            </div>

            @if (issueItems().length > 0) {
              <div class="recap-block">
                <h3 class="recap-title">Points à signaler ({{ issueItems().length }})</h3>
                <div class="issues-list">
                  @for (item of issueItems(); track item.label) {
                    <div class="issue-card" [class]="'issue-' + item.status.toLowerCase()">
                      <div class="issue-header">
                        <span class="issue-status-dot" [class]="'dot-' + item.status.toLowerCase()"></span>
                        <span class="issue-label">{{ item.label }}</span>
                        <span class="issue-status-text">{{ statusLabel(item.status) }}</span>
                      </div>
                      @if (item.notes) {
                        <div class="issue-notes">{{ item.notes }}</div>
                      }
                      @if (item.photoUrl) {
                        <img [src]="item.photoUrl" alt="Photo" class="issue-photo">
                      }
                    </div>
                  }
                </div>
              </div>
            }

            <div class="recap-block">
              <button type="button" class="notes-toggle" (click)="notesExpanded = !notesExpanded">
                <svg class="chevron" [class.open]="notesExpanded" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <polyline points="9 18 15 12 9 6"/>
                </svg>
                Notes générales (optionnel)
              </button>
              @if (notesExpanded) {
                <textarea [(ngModel)]="notes" rows="3" class="input" placeholder="Remarques supplémentaires..."></textarea>
              }
            </div>

          </div>
        }

        <!-- Sticky footer navigation -->
        <div class="sticky-footer">
          @if (currentStep > 1) {
            <button type="button" class="btn btn-secondary" (click)="prevStep()" [disabled]="submitting">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <polyline points="15 18 9 12 15 6"/>
              </svg>
              Précédent
            </button>
          } @else {
            <span class="footer-spacer"></span>
          }

          @if (currentStep < 3) {
            <button type="button" class="btn btn-primary" (click)="nextStep()" [disabled]="!canProceed()">
              Suivant
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <polyline points="9 18 15 12 9 6"/>
              </svg>
            </button>
          } @else {
            <button type="button" class="btn btn-primary btn-submit" (click)="submit()" [disabled]="submitting">
              @if (submitting) {
                <span class="btn-spinner"></span>
              } @else {
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <polyline points="20 6 9 17 4 12"/>
                </svg>
              }
              Valider et enregistrer
            </button>
          }
        </div>

      </div>
    }
  `,
  styles: [`
    .reception-page {
      max-width: min(720px, 100% - 24px);
      margin: 0 auto;
      padding: 0 0 100px;
    }

    /* Sticky header */
    /* Collé au bord haut de la zone de défilement, padding de la page compris (24 px, 16 px
       sur téléphone) : sinon la liste défile visible dans cette bande, au-dessus de l'en-tête */
    .sticky-header {
      position: sticky;
      top: -24px;
      z-index: 10;
      background: var(--paper-0, #fff);
      padding: 34px 0 0;
      margin: -24px -12px 16px;
      padding-left: 12px;
      padding-right: 12px;
      border-bottom: 1px solid var(--border);
    }

    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      color: var(--ink-3);
      text-decoration: none;
      font-size: 0.8125rem;
      &:hover { color: var(--ink-1); }
    }

    .step-indicator {
      display: flex;
      flex-direction: column;
      gap: 2px;
      margin: 8px 0 10px;
    }

    .step-label {
      font-size: 1rem;
      font-weight: 700;
      color: var(--ink-1);
    }

    .vehicle-info-sub {
      color: var(--ink-3);
      font-size: 0.8125rem;
    }

    .progress-bar {
      height: 4px;
      background: var(--border);
      border-radius: 2px;
      overflow: hidden;
      margin-bottom: 0;
    }

    .progress-fill {
      height: 100%;
      background: var(--primary);
      transition: width 0.3s ease;
    }

    /* Step content */
    .step-content {
      padding: 4px 0;
    }

    .field-group {
      margin-bottom: 20px;
    }

    .field-label {
      display: block;
      font-size: 0.875rem;
      font-weight: 600;
      color: var(--ink-2);
      margin-bottom: 8px;
    }

    .input {
      padding: 10px 14px;
      border: 1.5px solid var(--border);
      border-radius: 10px;
      font-size: 0.9375rem;
      background: var(--paper-1);
      color: var(--ink-1);
      width: 100%;
      box-sizing: border-box;
      &:focus { outline: none; border-color: var(--primary); }
    }

    .input-lg {
      padding: 14px 16px;
      font-size: 1rem;
      min-height: 48px;
    }

    .input-sm { padding: 8px 12px; font-size: 0.875rem; }

    textarea.input { resize: vertical; font-family: inherit; }

    /* Type toggle */
    .type-toggle {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 8px;
    }

    .toggle-btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      padding: 14px 16px;
      min-height: 52px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      color: var(--ink-2);
      font-weight: 600;
      font-size: 0.9375rem;
      border-radius: 10px;
      cursor: pointer;
      transition: all 0.15s;
      &.active {
        background: var(--primary);
        color: #fff;
        border-color: var(--primary);
      }
    }

    /* Fuel buttons */
    .fuel-buttons {
      display: grid;
      grid-template-columns: repeat(5, 1fr);
      gap: 6px;
    }

    .fuel-btn {
      padding: 14px 0;
      min-height: 48px;
      border: 1.5px solid var(--border);
      border-radius: 10px;
      background: var(--paper-1);
      color: var(--ink-2);
      font-weight: 700;
      font-size: 0.9375rem;
      cursor: pointer;
      transition: all 0.15s;
      &.active {
        background: var(--primary);
        color: #fff;
        border-color: var(--primary);
      }
    }

    /* Counter bar (step 2) */
    .counter-bar {
      position: sticky;
      top: 92px;
      z-index: 5;
      background: var(--paper-0, #fff);
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 10px 0;
      margin-bottom: 12px;
      border-bottom: 1px solid var(--border);
    }

    .counter-chip {
      display: inline-flex;
      align-items: baseline;
      gap: 6px;
      padding: 6px 12px;
      border-radius: 999px;
      font-size: 0.8125rem;
      font-weight: 600;
    }

    .counter-ok { background: #dcfce7; color: #15803d; }
    .counter-warn { background: #fef3c7; color: #b45309; }

    .counter-num { font-size: 1rem; font-weight: 800; }
    .counter-text { font-weight: 600; }

    .btn-reset-ok {
      margin-left: auto;
      display: inline-flex;
      align-items: center;
      gap: 4px;
      padding: 8px 14px;
      border: 1.5px solid #22c55e;
      background: transparent;
      color: #15803d;
      border-radius: 8px;
      font-weight: 600;
      font-size: 0.8125rem;
      cursor: pointer;
      transition: all 0.15s;
      &:hover { background: #22c55e; color: #fff; }
    }

    /* Category sections (collapsible) */
    .category-section {
      margin-bottom: 10px;
      border: 1px solid var(--border);
      border-radius: 12px;
      overflow: hidden;
      background: var(--paper-1);
    }

    .category-header {
      width: 100%;
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 14px 16px;
      min-height: 52px;
      background: transparent;
      border: none;
      cursor: pointer;
      text-align: left;
      transition: background 0.15s;
      &:hover { background: var(--paper-2, #f5f5f5); }
    }

    .category-title {
      flex: 1;
      font-size: 0.9375rem;
      font-weight: 700;
      color: var(--ink-1);
    }

    .category-badge {
      padding: 4px 10px;
      background: #dcfce7;
      color: #15803d;
      font-size: 0.75rem;
      font-weight: 600;
      border-radius: 999px;
      &.has-issue {
        background: #fef3c7;
        color: #b45309;
      }
    }

    .chevron {
      transition: transform 0.2s;
      color: var(--ink-3);
    }

    .category-section.collapsed .chevron {
      transform: rotate(-90deg);
    }

    .items-grid {
      display: flex;
      flex-direction: column;
      gap: 6px;
      padding: 6px 10px 10px;
    }

    /* Checklist item */
    .checklist-item {
      padding: 10px 12px;
      border-radius: 10px;
      border: 1.5px solid var(--border);
      background: var(--paper-0, #fff);
      transition: border-color 0.15s, background 0.15s;
    }

    .item-ok { border-left: 4px solid #22c55e; }
    .item-damaged { border-left: 4px solid #f59e0b; background: #fefce8; }
    .item-missing { border-left: 4px solid #ef4444; background: #fef2f2; }
    .item-not-checked { border-left: 4px solid #9ca3af; }

    .item-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      flex-wrap: wrap;
    }

    .item-label {
      font-size: 0.9375rem;
      font-weight: 500;
      color: var(--ink-1);
      flex: 1;
      min-width: 120px;
    }

    .status-pills {
      display: flex;
      gap: 4px;
      flex-shrink: 0;
    }

    .status-pill {
      width: 44px;
      height: 44px;
      min-width: 44px;
      min-height: 44px;
      border-radius: 8px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: all 0.15s;
      color: var(--ink-3);
      padding: 0;

      &.ok.active { background: #22c55e; border-color: #22c55e; color: #fff; }
      &.damaged.active { background: #f59e0b; border-color: #f59e0b; color: #fff; }
      &.missing.active { background: #ef4444; border-color: #ef4444; color: #fff; }
      &.not-checked.active { background: #9ca3af; border-color: #9ca3af; color: #fff; }
    }

    .item-details {
      margin-top: 10px;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .photo-actions {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .item-photo-thumb {
      width: 56px;
      height: 56px;
      border-radius: 8px;
      object-fit: cover;
      border: 1px solid var(--border);
    }

    .btn-photo {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 10px 14px;
      min-height: 40px;
      border: 1.5px solid var(--border);
      border-radius: 8px;
      background: var(--paper-1);
      color: var(--ink-2);
      font-size: 0.875rem;
      font-weight: 500;
      cursor: pointer;
      transition: all 0.15s;
      &:hover { border-color: var(--primary); color: var(--primary); }
      &.uploading { opacity: 0.6; pointer-events: none; }
    }

    /* Step 3: validation */
    .summary-counters {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 8px;
      margin-bottom: 20px;
    }

    .summary-card {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 14px 8px;
      border-radius: 12px;
      border: 1.5px solid var(--border);
      background: var(--paper-1);
      text-align: center;
    }

    .summary-ok { border-color: #22c55e; background: #f0fdf4; }
    .summary-damaged { border-color: #f59e0b; background: #fffbeb; }
    .summary-missing { border-color: #ef4444; background: #fef2f2; }
    .summary-nv { border-color: #9ca3af; background: #f9fafb; }

    .summary-num {
      font-size: 1.75rem;
      font-weight: 800;
      line-height: 1;
      color: var(--ink-1);
    }

    .summary-label {
      margin-top: 4px;
      font-size: 0.75rem;
      font-weight: 600;
      color: var(--ink-2);
    }

    .recap-block {
      margin-bottom: 20px;
      padding: 14px 16px;
      border: 1px solid var(--border);
      border-radius: 12px;
      background: var(--paper-1);
    }

    .recap-title {
      font-size: 0.9375rem;
      font-weight: 700;
      color: var(--ink-1);
      margin: 0 0 10px;
    }

    .recap-list {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .recap-row {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      font-size: 0.875rem;
    }

    .recap-key { color: var(--ink-3); }
    .recap-val { color: var(--ink-1); font-weight: 600; }

    .issues-list {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .issue-card {
      padding: 12px;
      border-radius: 10px;
      border-left: 4px solid var(--border);
      background: var(--paper-0, #fff);
      border: 1px solid var(--border);
    }

    .issue-damaged { border-left-color: #f59e0b; background: #fffbeb; }
    .issue-missing { border-left-color: #ef4444; background: #fef2f2; }

    .issue-header {
      display: flex;
      align-items: center;
      gap: 8px;
    }

    .issue-status-dot {
      width: 10px;
      height: 10px;
      border-radius: 50%;
      flex-shrink: 0;
    }

    .dot-damaged { background: #f59e0b; }
    .dot-missing { background: #ef4444; }

    .issue-label {
      flex: 1;
      font-weight: 600;
      font-size: 0.9375rem;
      color: var(--ink-1);
    }

    .issue-status-text {
      font-size: 0.75rem;
      font-weight: 600;
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ink-3);
    }

    .issue-notes {
      margin-top: 8px;
      font-size: 0.875rem;
      color: var(--ink-2);
      font-style: italic;
    }

    .issue-photo {
      display: block;
      margin-top: 10px;
      max-width: 120px;
      max-height: 120px;
      border-radius: 8px;
      object-fit: cover;
      border: 1px solid var(--border);
    }

    .notes-toggle {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      background: transparent;
      border: none;
      color: var(--ink-2);
      font-size: 0.9375rem;
      font-weight: 600;
      cursor: pointer;
      padding: 0;
      margin-bottom: 10px;
      .chevron { transition: transform 0.2s; }
      .chevron.open { transform: rotate(90deg); }
    }

    /* Sticky footer */
    .sticky-footer {
      position: fixed;
      bottom: 0;
      left: 0;
      right: 0;
      z-index: 20;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      padding: 12px 16px calc(12px + env(safe-area-inset-bottom));
      background: var(--paper-0, #fff);
      border-top: 1px solid var(--border);
      box-shadow: 0 -4px 12px rgba(0,0,0,0.05);
    }

    .footer-spacer { flex: 1; }

    .btn {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      padding: 14px 20px;
      min-height: 48px;
      border: none;
      border-radius: 10px;
      font-weight: 700;
      font-size: 0.9375rem;
      cursor: pointer;
      transition: all 0.15s;
      &:disabled { opacity: 0.5; cursor: not-allowed; }
    }

    .btn-primary {
      background: var(--primary);
      color: #fff;
      flex: 1;
      max-width: 280px;
      margin-left: auto;
      &:hover:not(:disabled) { filter: brightness(1.1); }
    }

    .btn-submit {
      max-width: none;
      flex: 2;
    }

    .btn-secondary {
      background: var(--paper-2, #f3f4f6);
      color: var(--ink-1);
      border: 1px solid var(--border);
      &:hover:not(:disabled) { background: var(--paper-1); }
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
      .summary-counters { grid-template-columns: repeat(2, 1fr); }
      .item-label { font-size: 0.875rem; }
      .status-pill { width: 42px; height: 42px; min-width: 42px; min-height: 42px; }
      .counter-bar { top: 88px; }
    }

    /* On mobile the global bottom navigation bar (fixed, ~72px, z-index 300)
       would cover the step footer. Lift the footer just above it. */
    @media (max-width: 768px) {
      .sticky-header {
        top: -16px;
        padding-top: 26px;
        margin-top: -16px;
      }
      .sticky-footer {
        bottom: calc(72px + env(safe-area-inset-bottom, 0px));
        padding-bottom: 12px;
      }
      .reception-page {
        padding-bottom: calc(160px + env(safe-area-inset-bottom, 0px));
      }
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

  currentStep: 1 | 2 | 3 = 1;
  notesExpanded = false;

  receptionType: 'ENTRY' | 'EXIT' = 'ENTRY';
  mileage: number | null = null;
  fuelLevel = '1/2';
  /** Vélo : ni kilométrage ni niveau de carburant. */
  isBike = false;
  performedBy = '';
  notes = '';

  fuelLevels = ['E', '1/4', '1/2', '3/4', 'F'];

  // Checklist par défaut adaptée au type de véhicule (AUTO/MOTO/CYCLE), construite au chargement.
  categories: ChecklistCategory[] = this.buildChecklist('AUTO');

  private mkItem(category: string, label: string): ChecklistItem {
    return { category, label, status: 'OK', notes: '', photoUrl: '', uploading: false };
  }

  private mkCategory(name: string, expanded: boolean, category: string, labels: string[]): ChecklistCategory {
    return { name, expanded, items: labels.map(l => this.mkItem(category, l)) };
  }

  /** Build the default reception checklist according to the vehicle type. */
  private buildChecklist(vehicleType: string | undefined | null): ChecklistCategory[] {
    const type = (vehicleType || 'AUTO').toUpperCase();

    if (type === 'MOTO') {
      return [
        this.mkCategory('Carrosserie / carénage', true, 'EXTERIEUR', ['Carénage AV', 'Carénage AR', 'Réservoir', 'Selle', 'Garde-boue AV', 'Garde-boue AR']),
        this.mkCategory('Optiques', false, 'EXTERIEUR', ['Phare AV', 'Feu AR', 'Clignotants', 'Rétroviseurs']),
        this.mkCategory('Pneumatiques', false, 'PNEUMATIQUES', ['Pneu AV', 'Pneu AR']),
        this.mkCategory('Transmission / freinage', false, 'MECANIQUE', ['Chaîne / courroie', 'Plaquettes AV', 'Plaquettes AR']),
        this.mkCategory('Équipements', false, 'EQUIPEMENTS', ['Carte grise', 'Antivol', 'Bulle / pare-brise']),
      ];
    }

    if (type === 'CYCLE') {
      return [
        this.mkCategory('Cadre & fourche', true, 'EXTERIEUR', ['Cadre', 'Fourche', 'Potence', 'Selle']),
        this.mkCategory('Roues', false, 'PNEUMATIQUES', ['Roue AV', 'Roue AR', 'Pneu AV', 'Pneu AR']),
        this.mkCategory('Freinage', false, 'MECANIQUE', ['Frein AV', 'Frein AR', 'Câbles / durites']),
        this.mkCategory('Transmission', false, 'MECANIQUE', ['Chaîne', 'Dérailleur', 'Pédalier']),
        this.mkCategory('Équipements', false, 'EQUIPEMENTS', ['Éclairage', 'Accessoires']),
      ];
    }

    // AUTO (défaut)
    return [
      this.mkCategory('Extérieur', true, 'EXTERIEUR', ['Pare-chocs AV', 'Pare-chocs AR', 'Aile AV G', 'Aile AV D', 'Aile AR G', 'Aile AR D', 'Capot', 'Coffre']),
      this.mkCategory('Vitrages', false, 'VITRAGES', ['Pare-brise', 'Lunette AR', 'Rétroviseur G', 'Rétroviseur D']),
      this.mkCategory('Pneumatiques', false, 'PNEUMATIQUES', ['Pneu AV G', 'Pneu AV D', 'Pneu AR G', 'Pneu AR D', 'Roue de secours']),
      this.mkCategory('Intérieur', false, 'INTERIEUR', ['Sièges', 'Moquettes', 'Tableau de bord', 'Volant']),
      this.mkCategory('Équipements', false, 'EQUIPEMENTS', ['Gilet sécurité', 'Triangle', 'Cric', 'Carte grise']),
    ];
  }

  ngOnInit(): void {
    this.vehicleId = this.route.snapshot.paramMap.get('id') || '';
    this.repairOrderId = this.route.snapshot.queryParamMap.get('repairOrderId');
    const typeParam = this.route.snapshot.queryParamMap.get('type');
    if (typeParam === 'ENTRY' || typeParam === 'EXIT') {
      this.receptionType = typeParam;
    }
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
        // Adapte la checklist au type de véhicule (moto/cycle/auto)
        this.categories = this.buildChecklist(vehicle.vehicleType);
        this.isBike = vehicle.vehicleType === 'CYCLE';
        if (this.isBike) {
          this.fuelLevel = '';
        } else if (vehicle.mileage) {
          this.mileage = vehicle.mileage;
        }
        this.loading = false;
      },
      error: () => {
        this.toast.error('Impossible de charger le véhicule.');
        this.loading = false;
      }
    });
  }

  // Step navigation
  stepTitle(): string {
    switch (this.currentStep) {
      case 1: return 'Infos rapides';
      case 2: return 'Inspection rapide';
      case 3: return 'Validation';
      default: return '';
    }
  }

  canProceed(): boolean {
    if (this.currentStep === 1) {
      return !!this.performedBy && (this.isBike || !!this.fuelLevel);
    }
    return true;
  }

  nextStep(): void {
    if (this.currentStep < 3 && this.canProceed()) {
      this.currentStep = (this.currentStep + 1) as 1 | 2 | 3;
      this.scrollToTop();
    }
  }

  prevStep(): void {
    if (this.currentStep > 1) {
      this.currentStep = (this.currentStep - 1) as 1 | 2 | 3;
      this.scrollToTop();
    }
  }

  private scrollToTop(): void {
    try {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch {
      window.scrollTo(0, 0);
    }
  }

  // Status counters & helpers
  countByStatus(status: ItemStatus): number {
    let count = 0;
    for (const cat of this.categories) {
      for (const item of cat.items) {
        if (item.status === status) count++;
      }
    }
    return count;
  }

  countToReview(): number {
    let count = 0;
    for (const cat of this.categories) {
      for (const item of cat.items) {
        if (item.status === 'DAMAGED' || item.status === 'MISSING' || item.status === 'NOT_CHECKED') count++;
      }
    }
    return count;
  }

  categoryIssueCount(cat: ChecklistCategory): number {
    let count = 0;
    for (const item of cat.items) {
      if (item.status === 'DAMAGED' || item.status === 'MISSING') count++;
    }
    return count;
  }

  issueItems(): ChecklistItem[] {
    const out: ChecklistItem[] = [];
    for (const cat of this.categories) {
      for (const item of cat.items) {
        if (item.status === 'DAMAGED' || item.status === 'MISSING') out.push(item);
      }
    }
    return out;
  }

  statusLabel(status: ItemStatus): string {
    switch (status) {
      case 'OK': return 'OK';
      case 'DAMAGED': return 'Endommagé';
      case 'MISSING': return 'Manquant';
      case 'NOT_CHECKED': return 'Non vérifié';
    }
  }

  setAllOk(): void {
    for (const cat of this.categories) {
      for (const item of cat.items) {
        item.status = 'OK';
      }
    }
    this.toast.success('Tous les éléments marqués OK.');
  }

  uploadPhoto(item: ChecklistItem, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input?.files?.[0];
    if (!file) return;

    item.uploading = true;
    this.fileUploadService.uploadPhoto(file).subscribe({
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
      this.toast.error('Client introuvable pour ce véhicule.');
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
      mileage: this.isBike ? null : this.mileage,
      fuelLevel: this.isBike ? null : (this.fuelLevel || null),
      notes: this.notes || null,
      performedBy: this.performedBy || null,
      items: allItems
    };

    this.receptionService.create(this.garageId, payload).subscribe({
      next: () => {
        this.toast.success('PV enregistré');
        if (this.repairOrderId) {
          this.router.navigate(['/repair-orders', this.repairOrderId]);
        } else {
          this.router.navigate(['/vehicles', this.vehicleId]);
        }
      },
      error: () => {
        this.toast.error('Erreur lors de l\'enregistrement.');
        this.submitting = false;
      }
    });
  }
}
