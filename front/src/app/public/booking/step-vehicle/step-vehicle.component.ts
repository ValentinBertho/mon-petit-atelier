import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';
import { AuthService } from '../../../core/services/auth.service';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { ClientVehicle } from '../../../core/models/appointment.model';
import { BIKE_TYPES } from '../../../core/models/bike-types';

@Component({
  selector: 'app-step-vehicle',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-vehicle.component.html',
  styleUrl: './step-vehicle.component.scss'
})
export class StepVehicleComponent implements OnInit {
  currentStep = 3;
  slug = '';

  // Auth state
  isLoggedIn = false;

  // Logged-in flow
  vehicles: ClientVehicle[] = [];
  loadingVehicles = false;
  selectedVehicleId: string | null = null;
  showNewVehicleForm = false;

  // Form fields (shared)
  registrationNumber = '';
  serialNumber = '';
  bikeType = '';
  vehicleBrand = '';
  vehicleModel = '';
  clientNotes = '';

  readonly bikeTypes = BIKE_TYPES;

  /** Atelier vélo : pas d'immatriculation, on décrit le vélo. */
  get isBike(): boolean {
    return this.bookingState.isBike;
  }

  // Booking state (logged-in direct booking)
  bookingLoading = false;
  errorMessage = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService,
    private authService: AuthService,
    private clientPortalService: ClientPortalService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    if (!this.bookingState.state.selectedSlot) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    this.isLoggedIn = this.authService.isLoggedIn();

    const state = this.bookingState.state;
    this.registrationNumber = state.registrationNumber;
    this.serialNumber = state.serialNumber;
    this.bikeType = state.bikeType;
    this.vehicleBrand = state.vehicleBrand;
    this.vehicleModel = state.vehicleModel;
    this.clientNotes = state.clientNotes;
    if (state.vehicleId) this.selectedVehicleId = state.vehicleId;

    if (this.isLoggedIn) {
      this.loadVehicles();
    }
  }

  private loadVehicles(): void {
    this.loadingVehicles = true;
    this.clientPortalService.getVehicles().subscribe({
      next: (list) => {
        // Un atelier vélo ne propose que les vélos du client, un atelier auto que ses autres véhicules.
        this.vehicles = (list as ClientVehicle[])
          .filter(v => (v.vehicleType === 'CYCLE') === this.isBike);
        this.loadingVehicles = false;
        if (this.vehicles.length === 1 && !this.selectedVehicleId) {
          this.selectVehicle(this.vehicles[0]);
        }
      },
      error: () => { this.loadingVehicles = false; }
    });
  }

  selectVehicle(vehicle: ClientVehicle): void {
    this.selectedVehicleId = vehicle.id;
    this.showNewVehicleForm = false;
    this.registrationNumber = vehicle.registrationNumber;
    this.serialNumber = vehicle.serialNumber || '';
    this.bikeType = vehicle.bikeType || '';
    this.vehicleBrand = vehicle.brand || '';
    this.vehicleModel = vehicle.model || '';
  }

  toggleNewVehicleForm(): void {
    this.showNewVehicleForm = !this.showNewVehicleForm;
    if (this.showNewVehicleForm) {
      this.selectedVehicleId = null;
      this.registrationNumber = '';
      this.serialNumber = '';
      this.bikeType = '';
      this.vehicleBrand = '';
      this.vehicleModel = '';
    }
  }

  /** Nouveau véhicule saisi : une plaque pour une auto ; type, marque ou n° de série pour un vélo. */
  private get newVehicleDescribed(): boolean {
    if (this.isBike) {
      return !!(this.bikeType || this.vehicleBrand.trim() || this.serialNumber.trim());
    }
    return this.registrationNumber.trim().length > 0;
  }

  get isValid(): boolean {
    if (this.isLoggedIn) {
      return !!(this.selectedVehicleId || (this.showNewVehicleForm && this.newVehicleDescribed));
    }
    return this.newVehicleDescribed;
  }

  goNext(): void {
    if (!this.isValid) return;
    if (this.isLoggedIn) {
      this.bookDirectly();
    } else {
      this.bookingState.update({
        registrationNumber: this.isBike ? '' : this.registrationNumber.trim(),
        serialNumber: this.isBike ? this.serialNumber.trim() : '',
        bikeType: this.isBike ? this.bikeType : '',
        vehicleBrand: this.vehicleBrand.trim(),
        vehicleModel: this.vehicleModel.trim(),
        clientNotes: this.clientNotes.trim()
      });
      this.router.navigate(['/garage', this.slug, 'book', 'client']);
    }
  }

  private bookDirectly(): void {
    this.bookingLoading = true;
    this.errorMessage = '';

    const state = this.bookingState.state;
    const startTime = this.buildStartTime(state.selectedDate, state.selectedSlot!.startTime);

    const request: any = {
      startTime,
      serviceId: state.serviceId,
      clientNotes: this.clientNotes.trim() || undefined
    };

    if (this.selectedVehicleId) {
      request.vehicleId = this.selectedVehicleId;
    } else {
      if (this.isBike) {
        if (this.serialNumber.trim()) request.serialNumber = this.serialNumber.trim();
        if (this.bikeType) request.bikeType = this.bikeType;
      } else {
        request.registrationNumber = this.registrationNumber.trim();
      }
      if (this.vehicleBrand.trim()) request.vehicleBrand = this.vehicleBrand.trim();
      if (this.vehicleModel.trim()) request.vehicleModel = this.vehicleModel.trim();
    }

    this.clientPortalService.bookAppointment(this.slug, request).subscribe({
      next: (res) => {
        this.bookingState.update({
          confirmed: true,
          appointmentId: res.id || '',
          appointmentStatus: res.status || '',
          vehicleId: this.selectedVehicleId || '',
          registrationNumber: res.registrationNumber || this.registrationNumber,
          serialNumber: this.serialNumber,
          bikeType: this.bikeType,
          vehicleBrand: res.vehicleBrand || this.vehicleBrand,
          vehicleModel: res.vehicleModel || this.vehicleModel,
          clientNotes: this.clientNotes.trim()
        });
        this.router.navigate(['/garage', this.slug, 'book', 'confirmation']);
      },
      error: (err) => {
        this.bookingLoading = false;
        const msg = err?.error?.error;
        this.errorMessage = msg || 'Une erreur est survenue. Veuillez réessayer.';
      }
    });
  }

  private buildStartTime(date: string, time: string): string {
    if (time.includes('T')) return time;
    return `${date}T${time.substring(0, 5)}:00`;
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'slot']);
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
