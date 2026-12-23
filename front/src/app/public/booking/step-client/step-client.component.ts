import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';
import { AuthService } from '../../../core/services/auth.service';
import { AppointmentService } from '../../../core/services/appointment.service';
import { HoldSlotRequest } from '../../../core/models/appointment.model';

@Component({
  selector: 'app-step-client',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-client.component.html',
  styleUrl: './step-client.component.scss'
})
export class StepClientComponent implements OnInit {
  private authService = inject(AuthService);

  currentStep = 4;
  slug = '';

  firstName = '';
  lastName = '';
  email = '';
  phone = '';
  clientNotes = '';
  rgpdConsent = false;

  loading = false;
  errorMessage = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService,
    private appointmentService: AppointmentService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    this.bookingState.open(this.slug);
    const state = this.bookingState.state;
    if (state.confirmed) {
      this.router.navigate(['/garage', this.slug, 'book', 'confirmation'], { replaceUrl: true });
      return;
    }
    if (!state.selectedSlot || !this.bookingState.hasVehicle) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    const currentUser = this.authService.isClient() ? this.authService.getCurrentUser() : null;
    this.firstName = state.firstName || currentUser?.firstName || '';
    this.lastName = state.lastName || currentUser?.lastName || '';
    this.email = state.email || currentUser?.email || '';
    this.phone = state.phone;
    this.clientNotes = state.clientNotes;
    this.rgpdConsent = state.rgpdConsent;
  }

  /** À chaque frappe : une page rechargée ne fait pas ressaisir. */
  keep(): void {
    this.bookingState.update({
      firstName: this.firstName.trim(),
      lastName: this.lastName.trim(),
      email: this.email.trim(),
      phone: this.phone.trim(),
      clientNotes: this.clientNotes.trim(),
      rgpdConsent: this.rgpdConsent
    });
  }

  get isValid(): boolean {
    return this.firstName.trim().length > 0
      && this.lastName.trim().length > 0
      && this.email.trim().length > 0
      && this.phone.trim().length > 0
      && this.isValidEmail(this.email)
      && this.rgpdConsent;
  }

  private isValidEmail(email: string): boolean {
    const re = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return re.test(email.trim());
  }

  goNext(): void {
    if (!this.isValid || this.loading) return;

    this.loading = true;
    this.errorMessage = '';
    this.keep();

    const state = this.bookingState.state;

    const holdRequest: HoldSlotRequest = {
      startTime: state.selectedSlot!.startTime,
      serviceId: state.serviceId,
      serviceDurationMinutes: state.serviceDuration,
      email: state.email,
      firstName: state.firstName,
      lastName: state.lastName,
      phone: state.phone,
      registrationNumber: state.registrationNumber,
      vehicleBrand: state.vehicleBrand,
      vehicleModel: state.vehicleModel,
      serialNumber: state.serialNumber || undefined,
      bikeType: state.bikeType || undefined,
      clientNotes: state.clientNotes,
      previousSessionToken: state.sessionToken || undefined
    };

    this.appointmentService.holdPublicSlot(this.slug, holdRequest).subscribe({
      next: (response) => {
        this.bookingState.hold(response);
        this.router.navigate(['/garage', this.slug, 'book', 'otp']);
      },
      error: (err) => {
        this.loading = false;
        const message = err.error?.message || err.error?.error;
        if (err.status === 409) {
          this.router.navigate(['/garage', this.slug, 'book', 'slot'], { state: { notice: message } });
        } else {
          this.errorMessage = message || 'Le code n\'a pas pu être envoyé. Vérifiez votre connexion et réessayez.';
        }
      }
    });
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'vehicle']);
  }
}
