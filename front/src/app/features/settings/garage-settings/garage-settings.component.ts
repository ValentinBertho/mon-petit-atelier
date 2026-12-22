import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { QRCodeComponent } from 'angularx-qrcode';
import { ActivatedRoute } from '@angular/router';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { ModuleService } from '../../../core/services/module.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { VideoHelpComponent } from '../../../shared/components/video-help/video-help.component';
import { FileUploadService } from '../../../core/services/file-upload.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { Garage, GarageServiceModel, WorkshopCatalogItem } from '../../../core/models/garage.model';
import { serviceCategoriesFor, serviceCategoryLabel } from '../../../core/models/service-categories';
import { MechanicSettingsComponent } from '../mechanic-settings/mechanic-settings.component';
import { AvailabilitySettingsComponent } from '../availability-settings/availability-settings.component';
import { ClosureDaysComponent } from '../closure-days/closure-days.component';
import { AutomationSettingsComponent } from '../automation-settings/automation-settings.component';
import { InspectionTemplateSettingsComponent } from '../inspection-template-settings/inspection-template-settings.component';
import { OrTemplateSettingsComponent } from '../or-template-settings/or-template-settings.component';
import { NotificationsLogComponent } from '../notifications-log/notifications-log.component';
import { ActivityLogComponent } from '../activity-log/activity-log.component';
import { MessageTemplatesSettingsComponent } from '../message-templates-settings/message-templates-settings.component';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-garage-settings',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, QRCodeComponent, VideoHelpComponent,
    MechanicSettingsComponent, AvailabilitySettingsComponent, ClosureDaysComponent,
    AutomationSettingsComponent, InspectionTemplateSettingsComponent, OrTemplateSettingsComponent,
    NotificationsLogComponent, MessageTemplatesSettingsComponent, ActivityLogComponent],
  templateUrl: './garage-settings.component.html',
  styleUrl: './garage-settings.component.scss'
})
export class GarageSettingsComponent implements OnInit, OnDestroy {
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);

  get isBikeWorkshop(): boolean { return this.authService.isBikeWorkshop(); }
  moduleService = inject(ModuleService);
  private toastService = inject(ToastService);
  private fileUploadService = inject(FileUploadService);
  private confirmService = inject(ConfirmDialogService);

  private readonly destroy$ = new Subject<void>();

  form!: FormGroup;
  serviceForm!: FormGroup;
  catalogForm!: FormGroup;

  garage: Garage | null = null;
  services: GarageServiceModel[] = [];
  catalogItems: WorkshopCatalogItem[] = [];

  loading = true;
  saving = false;
  savingService = false;
  savingCatalog = false;

  error = '';
  success = '';

  uploadingLogo = false;

  editingServiceId: string | null = null;
  showServiceForm = false;

  editingCatalogId: string | null = null;
  showCatalogForm = false;

  activeTab: 'info' | 'services' | 'catalog' | 'mechanics' | 'msg-templates' | 'availabilities' | 'closures' | 'automations' | 'inspection-template' | 'or-templates' | 'notifications-log' | 'rgpd' | 'activity' = 'info';
  downloadingRgpd = false;
  lineTypes = ['PART', 'LABOR', 'OTHER'];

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
      description: [''],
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
      certifications: [''],
      legalForm: [''],
      directoryListed: [false]
    });

    this.serviceForm = this.fb.group({
      name: ['', Validators.required],
      description: [''],
      durationMinutes: [60, [Validators.required, Validators.min(15)]],
      estimatedPrice: [0, Validators.min(0)],
      category: [null as string | null],
      active: [true]
    });

    this.catalogForm = this.fb.group({
      name: ['', Validators.required],
      description: [''],
      defaultPriceHt: [0, [Validators.required, Validators.min(0)]],
      tvaRate: [20, [Validators.required, Validators.min(0)]],
      lineType: ['PART', Validators.required],
      active: [true]
    });

    this.loadGarage();
    this.loadServices();
    this.loadCatalog();
  }

  /** Catégories proposées selon le type d'activité choisi dans la fiche atelier. */
  get serviceCategories() {
    return serviceCategoriesFor(this.form.get('garageType')?.value);
  }

  categoryLabel(code: string | null | undefined): string {
    return serviceCategoryLabel(code);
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

        this.catalogForm.patchValue({
          tvaRate: garage.defaultTvaRate ?? 20
        });

        this.loading = false;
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

  private loadServices(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (services) => (this.services = services)
    });
  }

  private loadCatalog(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getCatalogItems(garageId, true).pipe(takeUntil(this.destroy$)).subscribe({
      next: (items) => (this.catalogItems = items)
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
        logoUrl: this.garage?.logoUrl,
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

  uploadLogo(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    this.uploadingLogo = true;
    this.fileUploadService.upload(file).pipe(takeUntil(this.destroy$)).subscribe({
      next: (url) => {
        this.uploadingLogo = false;
        const garageId = this.authService.getGarageId();
        if (!garageId || !this.garage) return;
        this.garageService.updateGarage(garageId, { ...this.form.value, logoUrl: url, allowedTvaRates: this.allowedTvaRates }).pipe(takeUntil(this.destroy$)).subscribe({
          next: (g) => { this.garage = g; this.toastService.success('Logo mis à jour.'); },
          error: () => this.toastService.error('Erreur lors de la sauvegarde du logo.')
        });
      },
      error: () => { this.uploadingLogo = false; this.toastService.error('Erreur lors de l\'upload du logo.'); }
    });
  }

  removeLogo(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.garage) return;
    this.garageService.updateGarage(garageId, { ...this.form.value, logoUrl: null, allowedTvaRates: this.allowedTvaRates }).pipe(takeUntil(this.destroy$)).subscribe({
      next: (g) => { this.garage = g; this.toastService.success('Logo supprimé.'); },
      error: () => this.toastService.error('Erreur lors de la suppression du logo.')
    });
  }

  setTab(tab: 'info' | 'services' | 'catalog' | 'mechanics' | 'msg-templates' | 'availabilities' | 'closures' | 'automations' | 'inspection-template' | 'or-templates' | 'notifications-log' | 'rgpd' | 'activity'): void {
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

  addService(): void {
    this.editingServiceId = null;
    this.serviceForm.reset({
      name: '',
      description: '',
      durationMinutes: 60,
      estimatedPrice: 0,
      category: null,
      active: true
    });
    this.showServiceForm = true;
  }

  editService(service: GarageServiceModel): void {
    this.editingServiceId = service.id;
    this.serviceForm.patchValue({ ...service, category: service.category ?? null });
    this.showServiceForm = true;
  }

  cancelServiceEdit(): void {
    this.showServiceForm = false;
    this.editingServiceId = null;
  }

  saveService(): void {
    if (this.serviceForm.invalid) {
      this.serviceForm.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.savingService = true;
    const data = this.serviceForm.value;

    const onDone = () => {
      this.showServiceForm = false;
      this.savingService = false;
      this.toastService.success(this.editingServiceId ? 'Service mis à jour.' : 'Service créé.');
      this.loadServices();
    };

    if (this.editingServiceId) {
      this.garageService.updateService(garageId, this.editingServiceId, data).pipe(takeUntil(this.destroy$)).subscribe({
        next: onDone,
        error: () => { this.savingService = false; this.toastService.error('Erreur lors de la mise à jour du service.'); }
      });
      return;
    }

    this.garageService.addService(garageId, data).pipe(takeUntil(this.destroy$)).subscribe({
      next: onDone,
      error: () => { this.savingService = false; this.toastService.error('Erreur lors de la création du service.'); }
    });
  }

  async deleteService(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Supprimer ce service ?')) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.deleteService(garageId, id).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => { this.toastService.success('Service supprimé.'); this.loadServices(); },
      error: () => this.toastService.error('Erreur lors de la suppression du service.')
    });
  }

  toggleServiceActive(service: GarageServiceModel): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService
      .updateService(garageId, service.id, {
        ...service,
        active: !service.active
      })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => { this.toastService.success('Statut du service mis à jour.'); this.loadServices(); },
        error: () => this.toastService.error('Erreur lors de la mise à jour du service.')
      });
  }

  addCatalogItem(): void {
    this.editingCatalogId = null;
    this.catalogForm.reset({
      name: '',
      description: '',
      defaultPriceHt: 0,
      tvaRate: this.form.get('defaultTvaRate')?.value || 20,
      lineType: 'PART',
      active: true
    });
    this.showCatalogForm = true;
  }

  editCatalogItem(item: WorkshopCatalogItem): void {
    this.editingCatalogId = item.id;
    this.catalogForm.patchValue(item);
    this.showCatalogForm = true;
  }

  cancelCatalogEdit(): void {
    this.showCatalogForm = false;
    this.editingCatalogId = null;
  }

  saveCatalogItem(): void {
    if (this.catalogForm.invalid) {
      this.catalogForm.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.savingCatalog = true;
    const data = this.catalogForm.value;

    const onDone = () => {
      this.showCatalogForm = false;
      this.savingCatalog = false;
      this.toastService.success(this.editingCatalogId ? 'Article mis à jour.' : 'Article créé.');
      this.loadCatalog();
    };

    if (this.editingCatalogId) {
      this.garageService.updateCatalogItem(garageId, this.editingCatalogId, data).pipe(takeUntil(this.destroy$)).subscribe({
        next: onDone,
        error: () => { this.savingCatalog = false; this.toastService.error('Erreur lors de la mise à jour de l\'article.'); }
      });
      return;
    }

    this.garageService.addCatalogItem(garageId, data).pipe(takeUntil(this.destroy$)).subscribe({
      next: onDone,
      error: () => { this.savingCatalog = false; this.toastService.error('Erreur lors de la création de l\'article.'); }
    });
  }

  async deleteCatalogItem(id: string): Promise<void> {
    if (!await this.confirmService.confirm('Supprimer cet article du catalogue ?')) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.deleteCatalogItem(garageId, id).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => { this.toastService.success('Article supprimé.'); this.loadCatalog(); },
      error: () => this.toastService.error('Erreur lors de la suppression de l\'article.')
    });
  }

  toggleCatalogItemActive(item: WorkshopCatalogItem): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService
      .updateCatalogItem(garageId, item.id, {
        ...item,
        active: !item.active
      })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => { this.toastService.success('Statut de l\'article mis à jour.'); this.loadCatalog(); },
        error: () => this.toastService.error('Erreur lors de la mise à jour de l\'article.')
      });
  }

  get publicUrl(): string {
    return this.garage?.slug ? `${window.location.origin}/garage/${this.garage.slug}` : '';
  }

  copyPublicUrl(): void {
    if (this.publicUrl) {
      navigator.clipboard.writeText(this.publicUrl);
    }
  }

  downloadQrCode(): void {
    const qrEl = document.querySelector('#qr-code-canvas canvas') as HTMLCanvasElement;
    if (!qrEl) return;
    const link = document.createElement('a');
    const safe = (this.garage?.name || 'atelier').toLowerCase().replace(/[^a-z0-9]+/g, '-');
    link.download = `qr-code-${safe}.png`;
    link.href = qrEl.toDataURL('image/png');
    link.click();
  }

  downloadQrPoster(): void {
    const qrEl = document.querySelector('#qr-code-canvas canvas') as HTMLCanvasElement;
    if (!qrEl) return;

    const W = 600, H = 860;
    const canvas = document.createElement('canvas');
    canvas.width = W;
    canvas.height = H;
    const ctx = canvas.getContext('2d')!;
    const FONT = 'Arial, Helvetica, sans-serif';
    const ORANGE = '#e85c0d';
    const DARK = '#0f172a';
    const WHITE = '#ffffff';

    // Background
    ctx.fillStyle = DARK;
    ctx.fillRect(0, 0, W, H);

    // Orange top bar
    ctx.fillStyle = ORANGE;
    ctx.fillRect(0, 0, W, 8);

    // Garage name
    ctx.fillStyle = WHITE;
    ctx.font = `bold 36px ${FONT}`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'alphabetic';
    ctx.fillText(this.garage?.name || '', W / 2, 85, W - 80);

    // Tagline
    ctx.fillStyle = 'rgba(255,255,255,0.6)';
    ctx.font = `20px ${FONT}`;
    ctx.fillText('Prenez rendez-vous en ligne', W / 2, 122);
    ctx.font = `14px ${FONT}`;
    ctx.fillText('24h/24 · 7j/7 · Rapide et gratuit', W / 2, 148);

    // White QR background
    const qrSize = 260, qrX = (W - qrSize) / 2, qrY = 185, pad = 16;
    ctx.fillStyle = WHITE;
    ctx.fillRect(qrX - pad, qrY - pad, qrSize + pad * 2, qrSize + pad * 2);

    // QR code image
    ctx.drawImage(qrEl, qrX, qrY, qrSize, qrSize);

    // URL under QR
    ctx.fillStyle = 'rgba(255,255,255,0.35)';
    ctx.font = `11px monospace`;
    ctx.fillText(this.publicUrl, W / 2, qrY + qrSize + pad + 22);

    // Separator
    ctx.fillStyle = 'rgba(255,255,255,0.1)';
    ctx.fillRect(60, 535, W - 120, 1);

    // Steps
    const steps = [
      ['1', 'Scannez le QR code'],
      ['2', 'Choisissez votre prestation'],
      ['3', 'Sélectionnez un créneau disponible'],
      ["4", "Confirmez — c'est réservé !"],
    ];
    steps.forEach(([num, label], i) => {
      const y = 578 + i * 50;
      ctx.fillStyle = ORANGE;
      ctx.beginPath();
      ctx.arc(92, y, 15, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = WHITE;
      ctx.font = `bold 13px ${FONT}`;
      ctx.textAlign = 'center';
      ctx.fillText(num, 92, y + 5);
      ctx.font = `16px ${FONT}`;
      ctx.textAlign = 'left';
      ctx.fillText(label, 118, y + 5);
    });

    // Orange bottom bar
    ctx.fillStyle = ORANGE;
    ctx.fillRect(0, H - 8, W, 8);

    // Footer
    ctx.fillStyle = 'rgba(255,255,255,0.3)';
    ctx.font = `12px ${FONT}`;
    ctx.textAlign = 'center';
    ctx.fillText('Propulsé par Mon Petit Atelier', W / 2, H - 18);

    const safe = (this.garage?.name || 'atelier').toLowerCase().replace(/[^a-z0-9]+/g, '-');
    const link = document.createElement('a');
    link.download = `affiche-reservation-${safe}.png`;
    link.href = canvas.toDataURL('image/png');
    link.click();
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
}
