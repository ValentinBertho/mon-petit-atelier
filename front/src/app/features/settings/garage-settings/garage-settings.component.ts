import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { Garage, GarageServiceModel } from '../../../core/models/garage.model';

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
  garage: Garage | null = null;
  services: GarageServiceModel[] = [];
  loading = true;
  saving = false;
  error = '';
  success = '';

  activeTab: 'info' | 'services' = 'info';

  // Service form
  serviceForm!: FormGroup;
  editingServiceId: string | null = null;
  showServiceForm = false;
  savingService = false;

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
      description: ['']
    });

    this.serviceForm = this.fb.group({
      name: ['', Validators.required],
      description: [''],
      durationMinutes: [60, [Validators.required, Validators.min(15)]],
      estimatedPrice: [0, Validators.min(0)],
      active: [true]
    });

    this.loadGarage();
    this.loadServices();
  }

  private loadGarage(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getGarage(garageId).subscribe({
      next: (garage) => {
        this.garage = garage;
        this.form.patchValue(garage);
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
      next: (services) => this.services = services
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    this.success = '';

    this.garageService.updateGarage(garageId, this.form.value).subscribe({
      next: (updatedGarage) => {
        this.garage = updatedGarage;
        this.saving = false;
        this.success = 'Informations mises a jour avec succes.';
        setTimeout(() => this.success = '', 4000);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la mise a jour.';
      }
    });
  }

  // Tab
  setTab(tab: 'info' | 'services'): void {
    this.activeTab = tab;
  }

  // Service CRUD
  addService(): void {
    this.editingServiceId = null;
    this.serviceForm.reset({ name: '', description: '', durationMinutes: 60, estimatedPrice: 0, active: true });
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

    if (this.editingServiceId) {
      this.garageService.updateService(garageId, this.editingServiceId, data).subscribe({
        next: () => {
          this.showServiceForm = false;
          this.savingService = false;
          this.loadServices();
        },
        error: () => {
          this.savingService = false;
        }
      });
    } else {
      this.garageService.addService(garageId, data).subscribe({
        next: () => {
          this.showServiceForm = false;
          this.savingService = false;
          this.loadServices();
        },
        error: () => {
          this.savingService = false;
        }
      });
    }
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

    this.garageService.updateService(garageId, service.id, {
      ...service,
      active: !service.active
    }).subscribe({
      next: () => this.loadServices()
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
