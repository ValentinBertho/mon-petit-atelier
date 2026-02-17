import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators, FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { GarageService } from '../../../core/services/garage.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { TimeSlot } from '../../../core/models/appointment.model';
import { GarageServiceModel } from '../../../core/models/garage.model';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';

@Component({
  selector: 'app-appointment-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, FormsModule],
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
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  form!: FormGroup;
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

  ngOnInit(): void {
    const today = new Date();
    this.minDate = today.toISOString().split('T')[0];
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

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).subscribe({ next: (services) => this.services = services.filter(s => s.active) });
    this.clientService.getClients(garageId, 0, 1000).subscribe({ next: (data) => this.clients = data.content || [] });
    this.mechanicService.getMechanics(garageId).subscribe({ next: (data) => this.mechanics = data || [] });

    if (this.isEditMode && this.appointmentId) {
      this.loadAppointment(garageId, this.appointmentId);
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
          this.onClientSelect(appt.clientId);
        }

        if (this.selectedDate && appt.serviceId) {
          this.onServiceOrDateChange();
        }
      },
      error: () => this.error = 'Erreur lors du chargement du rendez-vous'
    });
  }

  onServiceOrDateChange(): void {
    const serviceId = this.form.get('serviceId')?.value;
    if (!serviceId || !this.selectedDate) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loadingSlots = true;
    this.appointmentService.getAvailableSlots(garageId, this.selectedDate, serviceId).subscribe({
      next: (slots) => {
        this.availableSlots = slots;
        this.loadingSlots = false;
      },
      error: () => this.loadingSlots = false
    });
  }

  selectSlot(slot: TimeSlot): void {
    if (!slot.available) return;
    this.form.patchValue({ startTime: slot.startTime });
  }

  onClientSelect(clientId: string): void {
    this.form.patchValue({ clientId });
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) {
      this.vehicles = [];
      return;
    }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => this.vehicles = vehicles
    });
  }

  getSelectedClientName(): string {
    const clientId = this.form.get('clientId')?.value;
    const c = this.clients.find(x => x.id === clientId);
    return c ? `${c.firstName} ${c.lastName}` : '-';
  }

  getSelectedVehicleName(): string {
    const vehicleId = this.form.get('vehicleId')?.value;
    const v = this.vehicles.find(x => x.id === vehicleId);
    return v ? `${v.registrationNumber} - ${v.brand} ${v.model}` : '-';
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

    const payload = {
      serviceId: this.form.value.serviceId,
      vehicleId: this.form.value.vehicleId || null,
      startTime: this.form.value.startTime,
      clientNotes: this.form.value.clientNotes,
      mechanicId: this.form.value.mechanicId || null
    };

    if (this.isEditMode && this.appointmentId) {
      this.appointmentService.updateAppointment(garageId, this.appointmentId, payload).subscribe({
        next: (appointment) => this.router.navigate(['/appointments', appointment.id]),
        error: (err) => {
          this.saving = false;
          this.error = err.error?.message || 'Une erreur est survenue.';
        }
      });
      return;
    }

    this.appointmentService.createAppointment(garageId, payload).subscribe({
      next: () => this.router.navigate(['/appointments']),
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
      }
    });
  }
}
