import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { switchMap, of } from 'rxjs';
import { VehicleService } from '../../../core/services/vehicle.service';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { Client } from '../../../core/models/client.model';
import { BIKE_TYPES } from '../../../core/models/bike-types';
import { SpinnerComponent } from '../../../shared/components';

@Component({
  selector: 'app-vehicle-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './vehicle-form.component.html',
  styleUrl: './vehicle-form.component.scss'
})
export class VehicleFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private vehicleService = inject(VehicleService);
  private clientService = inject(ClientService);
  private authService = inject(AuthService);
  private garageService = inject(GarageService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  form!: FormGroup;
  newClientForm!: FormGroup;
  garageType = 'AUTO';
  isEdit = false;
  vehicleId = '';
  loading = false;
  saving = false;
  error = '';
  existingVehicleLoaded = false;

  clients: Client[] = [];
  loadingClients = false;
  clientSearchQuery = '';
  filteredClients: Client[] = [];
  selectedClientName = '';
  showClientDropdown = false;
  preselectedClientId = '';

  /** 'existing' = select from list, 'new' = inline creation */
  clientMode: 'existing' | 'new' = 'existing';

  bikeTypes = BIKE_TYPES;
  fuelTypes = ['ESSENCE', 'DIESEL', 'ELECTRIQUE', 'HYBRIDE', 'GPL', 'AUTRE'];
  fuelTypeLabels: Record<string, string> = {
    'ESSENCE': 'Essence',
    'DIESEL': 'Diesel',
    'ELECTRIQUE': 'Electrique',
    'HYBRIDE': 'Hybride',
    'GPL': 'GPL',
    'AUTRE': 'Autre'
  };

  ngOnInit(): void {
    this.form = this.fb.group({
      registrationNumber: [''],
      vehicleType: ['AUTO'],
      serialNumber: [''],
      bikeType: [''],
      brand: [''],
      model: [''],
      year: [null, [Validators.min(1900), Validators.max(2100)]],
      vin: [''],
      fuelType: [''],
      mileage: [null, [Validators.min(0)]],
      nextMotDate: [''],
      nextServiceDate: [''],
      notes: [''],
      clientId: ['']
    });

    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName: ['', [Validators.required, Validators.minLength(2)]],
      phone: [''],
      email: ['', Validators.email]
    });

    this.preselectedClientId = this.route.snapshot.queryParamMap.get('clientId') || '';
    this.loadClients();
    this.loadGarageType();

    this.vehicleId = this.route.snapshot.paramMap.get('id') || '';
    if (this.vehicleId) {
      this.isEdit = true;
      this.loadVehicle();
    }
  }

  /** Le type d'atelier vient de la session ; la fiche atelier n'est lue que pour une session plus ancienne. */
  private loadGarageType(): void {
    const fromSession = this.authService.getCurrentUser()?.garageType;
    if (fromSession) {
      this.applyGarageType(fromSession);
      return;
    }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.garageService.getGarage(garageId).subscribe({
      next: (garage) => this.applyGarageType(garage.garageType || 'AUTO')
    });
  }

  private applyGarageType(garageType: string): void {
    this.garageType = garageType;
    if (garageType === 'CYCLE' && !this.isEdit) {
      this.form.patchValue({ vehicleType: 'CYCLE' });
    }
  }

  get isBike(): boolean {
    return this.form.get('vehicleType')?.value === 'CYCLE';
  }

  private loadClients(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loadingClients = true;
    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => {
        this.clients = data.content || [];
        this.filteredClients = [...this.clients];
        this.loadingClients = false;

        if (this.preselectedClientId && !this.isEdit) {
          this.form.patchValue({ clientId: this.preselectedClientId });
          const found = this.clients.find(c => c.id === this.preselectedClientId);
          if (found) {
            this.selectedClientName = `${found.firstName} ${found.lastName}`;
          }
        }
      },
      error: () => {
        this.loadingClients = false;
      }
    });
  }

  private loadVehicle(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.vehicleService.getVehicle(garageId, this.vehicleId).subscribe({
      next: (vehicle) => {
        this.form.patchValue({ ...vehicle, bikeType: vehicle.bikeType || '' });
        this.loading = false;

        if (vehicle.clientId) {
          const found = this.clients.find(c => c.id === vehicle.clientId);
          if (found) {
            this.selectedClientName = `${found.firstName} ${found.lastName}`;
          } else if (vehicle.clientFullName) {
            this.selectedClientName = vehicle.clientFullName;
          }
        }
      },
      error: () => {
        this.error = 'Impossible de charger les données du véhicule.';
        this.loading = false;
      }
    });
  }

  setClientMode(mode: 'existing' | 'new'): void {
    this.clientMode = mode;
    this.form.patchValue({ clientId: '' });
    this.selectedClientName = '';
    this.clientSearchQuery = '';
    if (mode === 'new') this.newClientForm.reset();
  }

  onClientSearch(): void {
    if (!this.clientSearchQuery.trim()) {
      this.filteredClients = [...this.clients];
    } else {
      const q = this.clientSearchQuery.toLowerCase();
      this.filteredClients = this.clients.filter(c =>
        `${c.firstName} ${c.lastName}`.toLowerCase().includes(q) ||
        (c.email && c.email.toLowerCase().includes(q)) ||
        (c.phone && c.phone.includes(q))
      );
    }
    this.showClientDropdown = true;
  }

  onClientFocus(): void {
    this.filteredClients = [...this.clients];
    this.showClientDropdown = true;
  }

  selectClient(client: Client): void {
    this.form.patchValue({ clientId: client.id });
    this.selectedClientName = `${client.firstName} ${client.lastName}`;
    this.clientSearchQuery = '';
    this.showClientDropdown = false;
  }

  clearClient(): void {
    this.form.patchValue({ clientId: '' });
    this.selectedClientName = '';
    this.clientSearchQuery = '';
  }

  onSubmit(): void {
    if (this.clientMode === 'new' && this.newClientForm.invalid) {
      this.newClientForm.markAllAsTouched();
      return;
    }
    if (this.clientMode === 'existing' && !this.form.value.clientId) {
      this.error = 'Veuillez sélectionner un client.';
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const identificationError = this.identificationError();
    if (identificationError) {
      this.error = identificationError;
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';

    const clientId$ = this.clientMode === 'new'
      ? this.clientService.createClient(garageId, this.newClientForm.value)
      : of({ id: this.form.value.clientId } as Client);

    clientId$.pipe(
      switchMap((client) => {
        this.form.patchValue({ clientId: client.id });
        const data = this.buildPayload();
        return this.isEdit
          ? this.vehicleService.updateVehicle(garageId, this.vehicleId, data)
          : this.vehicleService.createVehicle(garageId, data);
      })
    ).subscribe({
      next: (vehicle) => {
        if (!this.isEdit && vehicle && vehicle.wasExisting) {
          this.saving = false;
          this.existingVehicleLoaded = true;
          this.form.patchValue(vehicle);
          this.vehicleId = vehicle.id;
          this.isEdit = true;
          return;
        }
        this.router.navigate(['/vehicles']);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue lors de l\'enregistrement.';
      }
    });
  }

  /** Une auto se reconnaît à sa plaque, un vélo à sa marque ou à son numéro de série. */
  private identificationError(): string {
    const v = this.form.value;
    if (this.isBike) {
      return (v.brand || '').trim() || (v.serialNumber || '').trim()
        ? '' : 'Indiquez au moins la marque ou le numéro de série du vélo.';
    }
    return (v.registrationNumber || '').trim() ? '' : 'L\'immatriculation est requise pour un véhicule automobile.';
  }

  /** Un vélo n'envoie ni plaque, ni carburant, ni kilométrage, ni contrôle technique. */
  private buildPayload(): any {
    const data = { ...this.form.value };
    if (this.isBike) {
      return { ...data, registrationNumber: '', vin: '', fuelType: '', mileage: null, nextMotDate: '',
        bikeType: data.bikeType || null };
    }
    return { ...data, bikeType: null, serialNumber: data.serialNumber || '' };
  }

  hasError(field: string): boolean {
    const control = this.form.get(field);
    return !!(control && control.invalid && control.touched);
  }

  getError(field: string): string {
    const control = this.form.get(field);
    if (!control || !control.errors) return '';

    if (control.errors['required']) {
      if (field === 'registrationNumber') return 'L\'immatriculation est requise pour un véhicule automobile.';
      if (field === 'clientId') return 'Le client est requis.';
      return 'Ce champ est requis.';
    }
    if (control.errors['min']) return `La valeur minimum est ${control.errors['min'].min}.`;
    if (control.errors['max']) return `La valeur maximum est ${control.errors['max'].max}.`;
    return 'Valeur invalide.';
  }
}
