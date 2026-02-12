import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { GarageService } from '../../../core/services/garage.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageServiceModel } from '../../../core/models/garage.model';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { TimeSlot } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-appointment-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink],
  templateUrl: './appointment-form.component.html',
  styleUrl: './appointment-form.component.scss'
})
export class AppointmentFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private appointmentService = inject(AppointmentService);
  private garageService = inject(GarageService);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);
  private router = inject(Router);

  form!: FormGroup;
  services: GarageServiceModel[] = [];
  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  availableSlots: TimeSlot[] = [];
  selectedDate = '';
  saving = false;
  error = '';
  loadingSlots = false;
  minDate = '';

  ngOnInit(): void {
    // Set minimum date to today
    const today = new Date();
    this.minDate = today.toISOString().split('T')[0];

    this.form = this.fb.group({
      serviceId: ['', Validators.required],
      vehicleId: [''],
      startTime: ['', Validators.required],
      clientNotes: [''],
      mechanicId: ['']
    });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).subscribe({
      next: (services) => this.services = services.filter(s => s.active)
    });

    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => this.clients = data.content || []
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
      error: () => {
        this.loadingSlots = false;
      }
    });
  }

  selectSlot(slot: TimeSlot): void {
    if (!slot.available) return;
    this.form.patchValue({ startTime: slot.startTime });
  }

  onClientSelect(clientId: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) {
      this.vehicles = [];
      return;
    }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => this.vehicles = vehicles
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

    this.appointmentService.createAppointment(garageId, this.form.value).subscribe({
      next: () => {
        this.router.navigate(['/appointments']);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
      }
    });
  }
}
