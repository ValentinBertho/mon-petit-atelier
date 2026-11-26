import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { BIKE_TYPES, bikeIdentificationValidator, newVehiclePayload, vehicleIdentifier } from '../../../core/models/bike-types';

@Component({
  selector: 'app-client-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './client-form.component.html',
  styleUrl: './client-form.component.scss'
})
export class ClientFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);
  /** Atelier vélo : le nouveau véhicule est un vélo (type, marque, n° de série), sans plaque. */
  readonly isBike = this.authService.isBikeWorkshop();
  readonly bikeTypes = BIKE_TYPES;
  readonly vehicleIdentifier = vehicleIdentifier;
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toastService = inject(ToastService);

  form!: FormGroup;
  vehicleForm!: FormGroup;
  isEdit = false;
  clientId = '';
  loading = false;
  saving = false;
  error = '';
  existingClientLoaded = false;
  addVehicle = false;
  /** Fiche déjà enregistrée avec ce numéro (même personne saisie deux fois ?). */
  samePhoneClient: { id: string; name: string } | null = null;
  private knownPhones: { id: string; name: string; phone: string }[] | null = null;

  fuelTypes = ['ESSENCE', 'DIESEL', 'HYBRIDE', 'ELECTRIQUE', 'GPL', 'AUTRE'];

  ngOnInit(): void {
    this.form = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName: ['', [Validators.required, Validators.minLength(2)]],
      email: ['', [Validators.email]],
      phone: ['', [Validators.pattern(/^[0-9+.\s()\-]{6,20}$/)]],
      addressLine1: [''],
      zipCode: ['', [Validators.pattern(/^[0-9A-Za-z \-]{3,10}$/)]],
      city: [''],
      companyName: ['', [Validators.maxLength(200)]],
      siren: ['', [Validators.pattern(/^\s*\d{3}\s?\d{3}\s?\d{3}\s*$/)]],
      vatNumber: ['', [Validators.pattern(/^\s*[A-Za-z]{2}[0-9A-Za-z ]{2,15}\s*$/)]],
      notes: [''],
      consentGiven: [true],
      emailOptOut: [false]
    });

    this.vehicleForm = this.fb.group({
      registrationNumber: ['', this.isBike ? [] : Validators.required],
      serialNumber: [''],
      bikeType: [''],
      brand: [''],
      model: [''],
      year: [null],
      fuelType: ['']
    }, { validators: this.isBike ? [bikeIdentificationValidator as any] : [] });

    this.clientId = this.route.snapshot.paramMap.get('id') || '';
    if (this.clientId) {
      this.isEdit = true;
      this.loadClient();
    }
  }

  private loadClient(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.clientService.getClient(garageId, this.clientId).subscribe({
      next: (client) => {
        this.form.patchValue(client);
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger les données du client.';
        this.loading = false;
      }
    });
  }

  toggleAddVehicle(): void {
    this.addVehicle = !this.addVehicle;
    if (!this.addVehicle) {
      this.vehicleForm.reset();
    }
  }

  /** 06 12 34 56 78, 06.12.34.56.78 et +33 6 12 34 56 78 sont le même numéro. */
  private static normalizePhone(phone: string | null | undefined): string {
    const digits = (phone || '').replace(/\D/g, '');
    return digits.startsWith('33') && digits.length === 11 ? '0' + digits.slice(2) : digits;
  }

  checkDuplicatePhone(): void {
    if (this.isEdit) return;
    const phone = ClientFormComponent.normalizePhone(this.form.get('phone')?.value);
    if (phone.length < 9) { this.samePhoneClient = null; return; }
    const match = () => {
      this.samePhoneClient = this.knownPhones?.find(c => c.phone === phone) ?? null;
    };
    if (this.knownPhones) { match(); return; }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => {
        this.knownPhones = (data.content || [])
          .filter((c: any) => c.phone)
          .map((c: any) => ({ id: c.id, name: `${c.firstName} ${c.lastName}`, phone: ClientFormComponent.normalizePhone(c.phone) }));
        match();
      },
      error: () => { this.knownPhones = []; }
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    if (this.addVehicle && !this.isEdit && this.vehicleForm.invalid) {
      this.vehicleForm.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    const data = {
      ...this.form.value,
      siren: (this.form.value.siren || '').replace(/\s/g, ''),
      vatNumber: (this.form.value.vatNumber || '').replace(/\s/g, '').toUpperCase(),
      companyName: (this.form.value.companyName || '').trim()
    };

    const obs = this.isEdit
      ? this.clientService.updateClient(garageId, this.clientId, data)
      : this.clientService.createClient(garageId, data);

    obs.subscribe({
      next: (client) => {
        if (!this.isEdit && client.wasExisting) {
          this.saving = false;
          this.existingClientLoaded = true;
          this.form.patchValue(client);
          this.clientId = client.id;
          this.isEdit = true;
          return;
        }
        if (!this.isEdit && this.addVehicle && this.vehicleForm.valid) {
          const vehicleData = newVehiclePayload({ ...this.vehicleForm.value, clientId: client.id }, this.isBike);
          this.vehicleService.createVehicle(garageId, vehicleData).subscribe({
            next: () => { this.toastService.success(this.isEdit ? 'Client mis à jour.' : 'Client créé avec succès.'); this.router.navigate(['/clients', client.id]); },
            error: () => {
              this.toastService.success(this.isEdit ? 'Client mis à jour.' : 'Client créé avec succès.');
              this.router.navigate(['/clients', client.id]);
            }
          });
        } else {
          this.toastService.success(this.isEdit ? 'Client mis à jour.' : 'Client créé avec succès.');
          this.router.navigate(['/clients', client.id]);
        }
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue lors de l\'enregistrement.';
        this.toastService.error(err.error?.message || 'Une erreur est survenue lors de l\'enregistrement.');
      }
    });
  }

  hasError(field: string): boolean {
    const control = this.form.get(field);
    return !!(control && control.invalid && control.touched);
  }

  hasVehicleError(field: string): boolean {
    const control = this.vehicleForm.get(field);
    return !!(control && control.invalid && control.touched);
  }

  getError(field: string): string {
    const control = this.form.get(field);
    if (!control || !control.errors) return '';

    if (control.errors['required']) return 'Ce champ est requis.';
    if (control.errors['minlength']) return `Minimum ${control.errors['minlength'].requiredLength} caracteres.`;
    if (control.errors['email']) return 'Adresse email invalide.';
    if (control.errors['pattern']) {
      if (field === 'phone') return 'Téléphone : chiffres, espaces, points, +, ( ) et - autorisés.';
      if (field === 'zipCode') return 'Code postal invalide (3 à 10 caractères).';
      if (field === 'siren') return 'Le SIREN compte 9 chiffres.';
      if (field === 'vatNumber') return 'Format attendu : FR suivi de 11 caractères (ex : FR12123456789).';
    }
    return 'Valeur invalide.';
  }
}
