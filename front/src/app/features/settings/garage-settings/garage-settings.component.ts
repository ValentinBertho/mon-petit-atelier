import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ActivatedRoute } from '@angular/router';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { ModuleService } from '../../../core/services/module.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { Garage } from '../../../core/models/garage.model';
import { PriceListComponent } from '../price-list/price-list.component';
import { MechanicSettingsComponent } from '../mechanic-settings/mechanic-settings.component';
import { AvailabilitySettingsComponent } from '../availability-settings/availability-settings.component';
import { ClosureDaysComponent } from '../closure-days/closure-days.component';
import { AutomationSettingsComponent } from '../automation-settings/automation-settings.component';
import { InspectionTemplateSettingsComponent } from '../inspection-template-settings/inspection-template-settings.component';
import { OrTemplateSettingsComponent } from '../or-template-settings/or-template-settings.component';
import { NotificationsLogComponent } from '../notifications-log/notifications-log.component';
import { CashJournalComponent } from '../cash-journal/cash-journal.component';
import { ActivityLogComponent } from '../activity-log/activity-log.component';
import { MessageTemplatesSettingsComponent } from '../message-templates-settings/message-templates-settings.component';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-garage-settings',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink,
    MechanicSettingsComponent, AvailabilitySettingsComponent, ClosureDaysComponent,
    AutomationSettingsComponent, InspectionTemplateSettingsComponent, OrTemplateSettingsComponent,
    NotificationsLogComponent, MessageTemplatesSettingsComponent, ActivityLogComponent, PriceListComponent, CashJournalComponent],
  templateUrl: './garage-settings.component.html',
  styleUrl: './garage-settings.component.scss'
})
export class GarageSettingsComponent implements OnInit, OnDestroy {
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);

  moduleService = inject(ModuleService);
  private toastService = inject(ToastService);

  private readonly destroy$ = new Subject<void>();

  form!: FormGroup;

  garage: Garage | null = null;
  priceCount = 0;

  loading = true;
  saving = false;

  error = '';
  success = '';

  activeTab: 'info' | 'prices' | 'mechanics' | 'msg-templates' | 'availabilities' | 'closures' | 'automations' | 'inspection-template' | 'or-templates' | 'notifications-log' | 'rgpd' | 'activity' | 'cash' = 'info';
  downloadingRgpd = false;

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  ngOnInit(): void {
    this.form = this.fb.group({
      name: ['', Validators.required],
      // Garde-fous souples (n'acceptent que des saisies manifestement aberrantes) :
      // SIRET = 14 chiffres (espaces de regroupement tolérés).
      siret: ['', Validators.pattern(/^[0-9 ]{14,20}$|^$/)],
      garageType: ['AUTO'],
      addressLine1: [''],
      addressLine2: [''],
      zipCode: [''],
      city: [''],
      phone: [''],
      email: ['', Validators.email],
      defaultTvaRate: [20, [Validators.required, Validators.min(0)]],
      allowedTvaRatesInput: ['20,10,5.5,0', Validators.required],
      // TVA UE : code pays (2 lettres) + 2 à 13 caractères.
      tvaIntracommunautaire: ['', Validators.pattern(/^[A-Za-z]{2}[0-9A-Za-z ]{2,13}$|^$/)],
      vatExempt: [false],
      vatOnDebits: [false],
      mediatorName: [''],
      mediatorUrl: [''],
      rcs: [''],
      rcsCity: [''],
      capitalSocial: [''],
      // IBAN : 14 à 34 caractères alphanumériques (espaces de regroupement tolérés).
      iban: ['', Validators.pattern(/^[A-Za-z0-9 ]{14,40}$|^$/)],
      // BIC/SWIFT : 8 ou 11 caractères alphanumériques.
      bic: ['', Validators.pattern(/^[A-Za-z0-9]{8}([A-Za-z0-9]{3})?$|^$/)],
      legalForm: [''],
      directoryListed: [false]
    });

    this.loadGarage();
  }

  get locationStatus(): 'located' | 'not-found' | 'pending' {
    if (this.garage?.located) return 'located';
    return this.garage?.geocodedAt ? 'not-found' : 'pending';
  }

  get allowedTvaRates(): number[] {
    const rawValue = String(this.form.get('allowedTvaRatesInput')?.value ?? '');
    const parsed = rawValue
      .split(',')
      .map((v) => Number(v.trim()))
      .filter((v) => !Number.isNaN(v) && v >= 0);
    return [...new Set(parsed)].sort((a, b) => a - b);
  }

  private loadGarage(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getGarage(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (garage) => {
        this.garage = garage;
        this.form.patchValue({
          ...garage,
          allowedTvaRatesInput: (garage.allowedTvaRates || []).join(',')
        });

        this.loading = false;
        if (this.route.snapshot.queryParamMap.get('onglet') === 'tarifs') this.activeTab = 'prices';
        if (this.route.snapshot.queryParamMap.get('onglet') === 'encaissements') this.activeTab = 'cash';
        if (this.route.snapshot.queryParamMap.has('champ')) {
          this.focusMissingLegalField(garage);
        }
      },
      error: () => {
        this.error = 'Impossible de charger les informations du garage.';
        this.loading = false;
      }
    });
  }

  /** Depuis « À traiter » ou la facturation : amène directement au champ à remplir. */
  private focusMissingLegalField(garage: Garage): void {
    const field = !garage.siret ? 'siret' : 'mediatorName';
    setTimeout(() => {
      const input = document.querySelector<HTMLInputElement>(`[formControlName="${field}"]`);
      input?.scrollIntoView({ block: 'center' });
      input?.focus({ preventScroll: true });
    });
  }

  fieldInvalid(name: string): boolean {
    const c = this.form.get(name);
    return !!(c && c.invalid && c.touched);
  }

  fieldError(name: string): string {
    const c = this.form.get(name);
    if (!c || !c.errors) return '';
    if (c.errors['email']) return 'Adresse email invalide.';
    if (c.errors['pattern']) {
      switch (name) {
        case 'siret': return 'Le SIRET doit comporter 14 chiffres.';
        case 'tvaIntracommunautaire': return 'Format attendu : code pays (2 lettres) + numéro, ex : FR12345678901.';
        case 'iban': return 'IBAN invalide (14 à 34 caractères).';
        case 'bic': return 'BIC/SWIFT invalide (8 ou 11 caractères).';
      }
    }
    return 'Valeur invalide.';
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error = 'Certains champs sont invalides — vérifiez les zones surlignées (SIRET, TVA, IBAN…).';
      return;
    }

    if (this.allowedTvaRates.length === 0) {
      this.error = 'Veuillez saisir au moins un taux de TVA autorisé.';
      return;
    }

    const defaultTvaRate = Number(this.form.get('defaultTvaRate')?.value ?? 20);
    if (!this.allowedTvaRates.includes(defaultTvaRate)) {
      this.error = 'La TVA par défaut doit être incluse dans les TVA autorisées.';
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    this.success = '';

    const { allowedTvaRatesInput: _ignored, ...raw } = this.form.value;
    this.garageService
      .updateGarage(garageId, {
        ...raw,
        allowedTvaRates: this.allowedTvaRates
      })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (updatedGarage) => {
          this.garage = updatedGarage;
          this.authService.updateGarageType(updatedGarage.garageType);
          this.saving = false;
          this.success = 'Informations mises à jour avec succès.';
          setTimeout(() => (this.success = ''), 4000);
          this.toastService.success('Informations mises à jour.');
        },
        error: (err) => {
          this.saving = false;
          this.error = err.error?.message || 'Erreur lors de la mise à jour.';
          this.toastService.error(err.error?.message || 'Erreur lors de la mise à jour.');
        }
      });
  }

  /** Modèles (messages, OR et devis, contrôle) : rarement touchés, repliés sous « Avancé ». */
  advancedOpen = false;

  isAdvancedTab(): boolean {
    return this.activeTab === 'msg-templates' || this.activeTab === 'or-templates' || this.activeTab === 'inspection-template';
  }

  setTab(tab: 'info' | 'prices' | 'mechanics' | 'msg-templates' | 'availabilities' | 'closures' | 'automations' | 'inspection-template' | 'or-templates' | 'notifications-log' | 'rgpd' | 'activity' | 'cash'): void {
    this.activeTab = tab;
  }

  downloadRgpdRegister(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.downloadingRgpd = true;
    this.garageService.downloadRgpdRegister(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url; a.download = 'registre-rgpd.pdf'; a.click();
        window.URL.revokeObjectURL(url);
        this.downloadingRgpd = false;
        this.toastService.success('Registre RGPD téléchargé.');
      },
      error: () => { this.downloadingRgpd = false; this.toastService.error('Erreur lors de la génération du registre.'); }
    });
  }
}
