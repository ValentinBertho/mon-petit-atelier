import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AppointmentRequest, Appointment } from '../../../core/models/appointment.model';
import { BookingStateService } from '../booking-state.service';

@Component({
  selector: 'app-step-confirmation',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './step-confirmation.component.html',
  styleUrl: './step-confirmation.component.scss'
})
export class StepConfirmationComponent implements OnInit {
  currentStep = 5;
  slug = '';

  loading = true;
  success = false;
  errorMessage = '';
  appointment: Appointment | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private appointmentService: AppointmentService,
    public bookingState: BookingStateService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    const state = this.bookingState.state;

    // Redirect if previous steps not completed
    if (!state.email || !state.selectedSlot) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    // If already confirmed, don't re-submit
    if (state.confirmed) {
      this.success = true;
      this.loading = false;
      return;
    }

    this.submitAppointment();
  }

  private submitAppointment(): void {
    const state = this.bookingState.state;

    const request: AppointmentRequest = {
      startTime: state.selectedSlot!.startTime,
      serviceId: state.serviceId,
      firstName: state.firstName,
      lastName: state.lastName,
      email: state.email,
      phone: state.phone,
      registrationNumber: state.registrationNumber,
      vehicleBrand: state.vehicleBrand,
      vehicleModel: state.vehicleModel,
      clientNotes: state.clientNotes || undefined
    };

    this.appointmentService.createPublicAppointment(this.slug, request).subscribe({
      next: (appointment) => {
        this.appointment = appointment;
        this.success = true;
        this.loading = false;
        this.bookingState.update({ confirmed: true });
      },
      error: (err) => {
        this.errorMessage = err.error?.message
          || 'Une erreur est survenue lors de la creation du rendez-vous. Veuillez reessayer.';
        this.success = false;
        this.loading = false;
      }
    });
  }

  formatDate(date: string): string {
    if (!date) return '';
    const d = new Date(date + 'T00:00:00');
    return d.toLocaleDateString('fr-FR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric'
    });
  }

  formatSlotTime(time: string): string {
    if (!time) return '';
    if (time.includes('T')) {
      const d = new Date(time);
      return d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    }
    return time.substring(0, 5);
  }

  goToGarage(): void {
    this.bookingState.reset();
    this.router.navigate(['/garage', this.slug]);
  }

  retry(): void {
    this.loading = true;
    this.errorMessage = '';
    this.submitAppointment();
  }
}
