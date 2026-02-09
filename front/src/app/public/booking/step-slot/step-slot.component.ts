import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { TimeSlot } from '../../../core/models/appointment.model';
import { BookingStateService } from '../booking-state.service';

@Component({
  selector: 'app-step-slot',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-slot.component.html',
  styleUrl: './step-slot.component.scss'
})
export class StepSlotComponent implements OnInit {
  currentStep = 2;
  slug = '';
  selectedDate = '';
  slots: TimeSlot[] = [];
  selectedSlot: TimeSlot | null = null;
  loading = false;
  slotsLoaded = false;
  minDate = '';
  garageName = '';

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

    // Set minimum date to today
    const today = new Date();
    this.minDate = today.toISOString().split('T')[0];

    // Redirect if no service selected
    if (!this.bookingState.state.serviceId) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    // Restore date if already selected
    if (this.bookingState.state.selectedDate) {
      this.selectedDate = this.bookingState.state.selectedDate;
      this.loadSlots();
    }
  }

  onDateChange(): void {
    if (this.selectedDate) {
      this.selectedSlot = null;
      this.loadSlots();
    }
  }

  private loadSlots(): void {
    this.loading = true;
    this.slotsLoaded = false;
    this.appointmentService.getPublicSlots(
      this.slug,
      this.selectedDate,
      this.bookingState.state.serviceId
    ).subscribe({
      next: (slots) => {
        this.slots = slots.filter(s => s.available);
        this.loading = false;
        this.slotsLoaded = true;
      },
      error: () => {
        this.slots = [];
        this.loading = false;
        this.slotsLoaded = true;
      }
    });
  }

  formatSlotTime(time: string): string {
    // Handles both "09:00" and "2025-01-01T09:00:00" formats
    if (time.includes('T')) {
      const date = new Date(time);
      return date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    }
    return time.substring(0, 5);
  }

  selectSlot(slot: TimeSlot): void {
    this.selectedSlot = slot;
  }

  isSelected(slot: TimeSlot): boolean {
    return this.selectedSlot?.startTime === slot.startTime
      && this.selectedSlot?.endTime === slot.endTime;
  }

  goNext(): void {
    if (this.selectedSlot && this.selectedDate) {
      this.bookingState.update({
        selectedDate: this.selectedDate,
        selectedSlot: {
          startTime: this.selectedSlot.startTime,
          endTime: this.selectedSlot.endTime
        }
      });
      this.router.navigate(['/garage', this.slug, 'book', 'vehicle']);
    }
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book']);
  }

  formatSelectedDate(): string {
    if (!this.selectedDate) return '';
    const date = new Date(this.selectedDate + 'T00:00:00');
    return date.toLocaleDateString('fr-FR', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric'
    });
  }
}
