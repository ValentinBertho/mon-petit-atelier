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

    if (!this.bookingState.hasVehicle) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    const state = this.bookingState.state;
    if (state.firstName) {
      this.firstName = state.firstName;
      this.lastName = state.lastName;
      this.email = state.email;
      this.phone = state.phone;
      this.clientNotes = state.clientNotes;
    } else {
      const currentUser = this.authService.getCurrentUser();
      if (currentUser && currentUser.role === 'CLIENT') {
        this.firstName = currentUser.firstName || '';
        this.lastName = currentUser.lastName || '';
        this.email = currentUser.email || '';
      }
    }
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

    const state = this.bookingState.state;

    const holdRequest: HoldSlotRequest = {
      startTime: state.selectedSlot!.startTime,
      serviceId: state.serviceId,
      serviceDurationMinutes: state.serviceDuration,
      email: this.email.trim(),
      firstName: this.firstName.trim(),
      lastName: this.lastName.trim(),
      phone: this.phone.trim(),
      registrationNumber: state.registrationNumber,
      vehicleBrand: state.vehicleBrand,
      vehicleModel: state.vehicleModel,
      serialNumber: state.serialNumber || undefined,
      bikeType: state.bikeType || undefined,
      clientNotes: this.clientNotes.trim()
    };

    this.appointmentService.holdPublicSlot(this.slug, holdRequest).subscribe({
      next: (response) => {
        this.bookingState.update({
          firstName: this.firstName.trim(),
          lastName: this.lastName.trim(),
          email: this.email.trim(),
          phone: this.phone.trim(),
          clientNotes: this.clientNotes.trim(),
          sessionToken: response.sessionToken,
          holdExpiresAt: response.expiresAt,
          maskedEmail: response.email
        });
        this.router.navigate(['/garage', this.slug, 'book', 'otp']);
      },
      error: (err) => {
        this.errorMessage = err.error?.message
          || 'Ce créneau n\'est plus disponible. Veuillez en choisir un autre.';
        this.loading = false;
      }
    });
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'vehicle']);
  }
}
