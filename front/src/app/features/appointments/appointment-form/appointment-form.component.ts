import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators, FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { switchMap, of } from 'rxjs';
import { AppointmentService } from '../../../core/services/appointment.service';
import { GarageService } from '../../../core/services/garage.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SearchableSelectComponent, SelectOption } from '../../../shared/components/searchable-select/searchable-select.component';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';
import { TimeSlot } from '../../../core/models/appointment.model';
import { GarageServiceModel } from '../../../core/models/garage.model';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { BIKE_TYPES, bikeIdentificationValidator, newVehiclePayload, vehicleIdentifier } from '../../../core/models/bike-types';

@Component({
  selector: 'app-appointment-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, FormsModule, SearchableSelectComponent, CarSideComponent],
  templateUrl: './appointment-form.component.html',
  styleUrl: './appointment-form.component.scss'
})
export class AppointmentFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private appointmentService = inject(AppointmentService);
  private garageService = inject(GarageService);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private mechanicService = inject(MechanicService);
  private authService = inject(AuthService);
  /** Atelier vélo : le nouveau véhicule est un vélo (type, marque, n° de série), sans plaque. */
  readonly isBike = this.authService.isBikeWorkshop();
  readonly bikeTypes = BIKE_TYPES;
  readonly vehicleIdentifier = vehicleIdentifier;
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private toastService = inject(ToastService);

  form!: FormGroup;
  newClientForm!: FormGroup;
  newVehicleForm!: FormGroup;

  services: GarageServiceModel[] = [];
  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  mechanics: any[] = [];
  availableSlots: TimeSlot[] = [];
  selectedDate = '';
  saving = false;
  error = '';
  loadingSlots = false;
  minDate = '';
  appointmentId: string | null = null;
  isEditMode = false;

  /** 'existing' = select from list, 'new' = inline creation */
  clientMode: 'existing' | 'new' = 'existing';
  /** 'none' = no vehicle, 'existing' = select, 'new' = inline creation */
  vehicleMode: 'none' | 'existing' | 'new' = 'none';

  get clientOptions(): SelectOption[] {
    return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
  }

  fuelTypes = ['ESSENCE', 'DIESEL', 'HYBRIDE', 'ELECTRIQUE', 'GPL', 'AUTRE'];

  ngOnInit(): void {
    const today = new Date();
    this.minDate = `${today.getFullYear()}-${String(today.getMonth()+1).padStart(2,'0')}-${String(today.getDate()).padStart(2,'0')}`;
    this.appointmentId = this.route.snapshot.paramMap.get('id');
    this.isEditMode = !!this.appointmentId;

    this.form = this.fb.group({
      serviceId: ['', Validators.required],
      clientId: [''],
      vehicleId: [''],
      startTime: ['', Validators.required],
      clientNotes: [''],
      mechanicId: ['']
    });

    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName: ['', [Validators.required, Validators.minLength(2)]],
      phone: [''],
      email: ['', Validators.email]
    });

    this.newVehicleForm = this.fb.group({
      registrationNumber: ['', this.isBike ? [] : Validators.required],
      serialNumber: [''],
      bikeType: [''],
      brand: [''],
      model: [''],
      year: [null],
      fuelType: ['']
    }, { validators: this.isBike ? [bikeIdentificationValidator as any] : [] });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).subscribe({ next: (s) => this.services = s.filter(x => x.active) });
    this.clientService.getClients(garageId, 0, 1000).subscribe({ next: (data) => this.clients = data.content || [] });
    this.mechanicService.getMechanics(garageId).subscribe({ next: (data) => this.mechanics = data || [] });

    if (this.isEditMode && this.appointmentId) {
      this.loadAppointment(garageId, this.appointmentId);
    } else {
      const qp = this.route.snapshot.queryParamMap;
      const preClientId = qp.get('clientId');
      const preVehicleId = qp.get('vehicleId');
      if (preClientId) {
        this.form.patchValue({ clientId: preClientId });
        this.clientMode = 'existing';
        this.clientService.getClients(garageId, 0, 1000).subscribe({
          next: (data) => {
            this.clients = data.content || [];
            this.onClientSelect(preClientId);
            if (preVehicleId) {
              this.vehicleService.getByClient(garageId, preClientId).subscribe({
                next: (vehicles) => {
                  this.vehicles = vehicles;
                  this.form.patchValue({ vehicleId: preVehicleId });
                  this.vehicleMode = 'existing';
                }
              });
            }
          }
        });
      }
    }
  }

  private loadAppointment(garageId: string, appointmentId: string): void {
    this.appointmentService.getAppointment(garageId, appointmentId).subscribe({
      next: (appt) => {
        this.selectedDate = (appt.startTime || '').split('T')[0] || '';
        this.form.patchValue({
          serviceId: appt.serviceId || '',
          clientId: appt.clientId || '',
          vehicleId: appt.vehicleId || '',
          startTime: appt.startTime,
          clientNotes: appt.clientNotes || '',
          mechanicId: appt.mechanicId || ''
        });
        if (appt.clientId) {
          this.clientMode = 'existing';
          this.onClientSelect(appt.clientId);
        }
        if (appt.vehicleId) {
          this.vehicleMode = 'existing';
        }
        if (this.selectedDate && appt.serviceId) {
          this.onServiceOrDateChange();
        }
      },
      error: () => this.error = 'Erreur lors du chargement du rendez-vous'
    });
  }

  setClientMode(mode: 'existing' | 'new'): void {
    this.clientMode = mode;
    this.vehicles = [];
    this.vehicleMode = 'none';
    this.form.patchValue({ clientId: '', vehicleId: '' });
    if (mode === 'new') this.newClientForm.reset();
  }

  setVehicleMode(mode: 'none' | 'existing' | 'new'): void {
    this.vehicleMode = mode;
    this.form.patchValue({ vehicleId: '' });
    if (mode === 'new') this.newVehicleForm.reset();
  }

  onServiceOrDateChange(): void {
    const serviceId = this.form.get('serviceId')?.value;
    if (!serviceId || !this.selectedDate) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loadingSlots = true;
    this.form.patchValue({ startTime: '' });
    this.appointmentService.getAvailableSlots(garageId, this.selectedDate, serviceId).subscribe({
      next: (slots) => { this.availableSlots = slots; this.loadingSlots = false; },
      error: () => this.loadingSlots = false
    });
  }

  selectSlot(slot: TimeSlot): void {
    if (!slot.available) return;
    this.form.patchValue({ startTime: slot.startTime });
  }

  onClientSelect(clientId: string): void {
    this.form.patchValue({ clientId, vehicleId: '' });
    this.vehicleMode = 'none';
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) { this.vehicles = []; return; }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
        if (vehicles.length > 0) this.vehicleMode = 'existing';
      }
    });
  }

  get hasClientIdentified(): boolean {
    return this.clientMode === 'new'
      ? (this.newClientForm.get('firstName')?.value?.length ?? 0) > 0
      : !!this.form.get('clientId')?.value;
  }

  getSelectedClientName(): string {
    const clientId = this.form.get('clientId')?.value;
    const c = this.clients.find(x => x.id === clientId);
    return c ? `${c.firstName} ${c.lastName}` : '-';
  }

  getSelectedVehicleName(): string {
    const vehicleId = this.form.get('vehicleId')?.value;
    const v = this.vehicles.find(x => x.id === vehicleId);
    return v ? `${vehicleIdentifier(v)} - ${v.brand} ${v.model}` : '-';
  }

  onSubmit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    if (this.clientMode === 'new' && this.newClientForm.invalid) {
      this.newClientForm.markAllAsTouched();
      return;
    }
    if (this.vehicleMode === 'new' && this.newVehicleForm.invalid) {
      this.newVehicleForm.markAllAsTouched();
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
        const clientId = client.id;
        this.form.patchValue({ clientId });

        if (this.vehicleMode === 'new') {
          const vehicleData = newVehiclePayload({ ...this.newVehicleForm.value, clientId }, this.isBike);
          return this.vehicleService.createVehicle(garageId, vehicleData).pipe(
            switchMap((vehicle) => {
              this.form.patchValue({ vehicleId: vehicle.id });
              return of(null);
            })
          );
        }
        return of(null);
      })
    ).subscribe({
      next: () => this.saveAppointment(garageId),
      error: (err) => { this.saving = false; this.error = err.error?.message || 'Erreur lors de la création.'; this.toastService.error(err.error?.message || 'Erreur lors de la création.'); }
    });
  }

  private saveAppointment(garageId: string): void {
    const payload = {
      serviceId: this.form.value.serviceId,
      clientId: this.form.value.clientId || null,
      vehicleId: this.form.value.vehicleId || null,
      startTime: this.form.value.startTime,
      clientNotes: this.form.value.clientNotes,
      mechanicId: this.form.value.mechanicId || null
    };

    if (this.isEditMode && this.appointmentId) {
      this.appointmentService.updateAppointment(garageId, this.appointmentId, payload).subscribe({
        next: (a) => { this.toastService.success('Rendez-vous mis à jour.'); this.router.navigate(['/appointments', a.id]); },
        error: (err) => { this.saving = false; this.error = err.error?.message || 'Une erreur est survenue.'; this.toastService.error(err.error?.message || 'Une erreur est survenue.'); }
      });
      return;
    }

    this.appointmentService.createAppointment(garageId, payload).subscribe({
      next: () => { this.toastService.success('Rendez-vous créé avec succès.'); this.router.navigate(['/appointments']); },
      error: (err) => { this.saving = false; this.error = err.error?.message || 'Une erreur est survenue.'; this.toastService.error(err.error?.message || 'Une erreur est survenue.'); }
    });
  }

  isVehicleSelected(v: any): boolean { return this.form.get('vehicleId')?.value === v.id; }
  selectVehicle(v: any): void { this.form.get('vehicleId')?.setValue(v.id); }
  getVehicleLabel(v: any): string { return [v.brand, v.model].filter(Boolean).join(' ') || 'Véhicule'; }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
}
