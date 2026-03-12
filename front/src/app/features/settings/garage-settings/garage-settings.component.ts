import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { Garage, GarageServiceModel, WorkshopCatalogItem } from '../../../core/models/garage.model';

@Component({
  selector: 'app-garage-settings',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './garage-settings.component.html',
  styleUrl: './garage-settings.component.scss'
})
export class GarageSettingsComponent implements OnInit {
  private fb = inject(FormBuilder);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);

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

  editingServiceId: string | null = null;
  showServiceForm = false;

  editingCatalogId: string | null = null;
  showCatalogForm = false;

  activeTab: 'info' | 'services' | 'catalog' = 'info';
  lineTypes = ['PART', 'LABOR', 'OTHER'];

  ngOnInit(): void {
    this.form = this.fb.group({
      name: ['', Validators.required],
      siret: [''],
      garageType: ['AUTO'],
      addressLine1: [''],
      addressLine2: [''],
      zipCode: [''],
      city: [''],
      phone: [''],
      email: ['', Validators.email],
      description: [''],
      defaultTvaRate: [20, [Validators.required, Validators.min(0)]],
      allowedTvaRatesInput: ['20,10,5.5,0', Validators.required]
    });

    this.serviceForm = this.fb.group({
      name: ['', Validators.required],
      description: [''],
      durationMinutes: [60, [Validators.required, Validators.min(15)]],
      estimatedPrice: [0, Validators.min(0)],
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

    this.garageService.getGarage(garageId).subscribe({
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
      },
      error: () => {
        this.error = 'Impossible de charger les informations du garage.';
        this.loading = false;
      }
    });
  }

  private loadServices(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).subscribe({
      next: (services) => (this.services = services)
    });
  }

  private loadCatalog(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getCatalogItems(garageId, true).subscribe({
      next: (items) => (this.catalogItems = items)
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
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
      .subscribe({
        next: (updatedGarage) => {
          this.garage = updatedGarage;
          this.saving = false;
          this.success = 'Informations mises à jour avec succès.';
          setTimeout(() => (this.success = ''), 4000);
        },
        error: (err) => {
          this.saving = false;
          this.error = err.error?.message || 'Erreur lors de la mise à jour.';
        }
      });
  }

  setTab(tab: 'info' | 'services' | 'catalog'): void {
    this.activeTab = tab;
  }

  addService(): void {
    this.editingServiceId = null;
    this.serviceForm.reset({
      name: '',
      description: '',
      durationMinutes: 60,
      estimatedPrice: 0,
      active: true
    });
    this.showServiceForm = true;
  }

  editService(service: GarageServiceModel): void {
    this.editingServiceId = service.id;
    this.serviceForm.patchValue(service);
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
      this.loadServices();
    };

    if (this.editingServiceId) {
      this.garageService.updateService(garageId, this.editingServiceId, data).subscribe({
        next: onDone,
        error: () => (this.savingService = false)
      });
      return;
    }

    this.garageService.addService(garageId, data).subscribe({
      next: onDone,
      error: () => (this.savingService = false)
    });
  }

  deleteService(id: string): void {
    if (!confirm('Supprimer ce service ?')) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.deleteService(garageId, id).subscribe({
      next: () => this.loadServices()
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
      .subscribe({
        next: () => this.loadServices()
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
      this.loadCatalog();
    };

    if (this.editingCatalogId) {
      this.garageService.updateCatalogItem(garageId, this.editingCatalogId, data).subscribe({
        next: onDone,
        error: () => (this.savingCatalog = false)
      });
      return;
    }

    this.garageService.addCatalogItem(garageId, data).subscribe({
      next: onDone,
      error: () => (this.savingCatalog = false)
    });
  }

  deleteCatalogItem(id: string): void {
    if (!confirm('Supprimer cet article du catalogue ?')) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.deleteCatalogItem(garageId, id).subscribe({
      next: () => this.loadCatalog()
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
      .subscribe({
        next: () => this.loadCatalog()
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
}
