import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { TimeSlot, NearestSlot } from '../../../core/models/appointment.model';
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

  nearestSlots: NearestSlot[] = [];
  nearestLoading = false;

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

    const today = new Date();
    this.minDate = today.toISOString().split('T')[0];

    if (!this.bookingState.state.serviceId) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    if (this.bookingState.state.selectedDate) {
      this.selectedDate = this.bookingState.state.selectedDate;
      this.loadSlots();
    }
  }

  onDateChange(): void {
    if (this.selectedDate) {
      this.selectedSlot = null;
      this.nearestSlots = [];
      this.loadSlots();
    }
  }

  private loadSlots(): void {
    this.loading = true;
    this.slotsLoaded = false;
    this.nearestSlots = [];

    this.appointmentService.getPublicSlots(
      this.slug,
      this.selectedDate,
      this.bookingState.state.serviceId
    ).subscribe({
      next: (slots) => {
        const now = new Date();
        const seen = new Set<string>();
        this.slots = slots.filter(s => {
          if (!s.available) return false;
          if (seen.has(s.startTime)) return false;
          if (this.isSlotInPast(s.startTime)) return false;
          seen.add(s.startTime);
          return true;
        });
        this.loading = false;
        this.slotsLoaded = true;
        if (this.slots.length === 0) {
          this.loadNearestSlots();
        }
      },
      error: () => {
        this.slots = [];
        this.loading = false;
        this.slotsLoaded = true;
        this.loadNearestSlots();
      }
    });
  }

  private loadNearestSlots(): void {
    this.nearestLoading = true;
    this.appointmentService.getNearestPublicSlots(
      this.slug,
      this.selectedDate,
      this.bookingState.state.serviceId,
      5
    ).subscribe({
      next: (nearest) => {
        this.nearestSlots = nearest;
        this.nearestLoading = false;
      },
      error: () => {
        this.nearestSlots = [];
        this.nearestLoading = false;
      }
    });
  }

  selectNearestSlot(nearest: NearestSlot): void {
    if (this.isSlotInPast(nearest.startTime, nearest.date?.substring(0, 10))) return;
    this.selectedDate = nearest.date.substring(0, 10);
    this.selectedSlot = { startTime: nearest.startTime, endTime: nearest.endTime, available: true };
    this.nearestSlots = [];
    this.loadSlots();
  }

  formatSlotTime(time: string): string {
    if (time.includes('T')) {
      const date = new Date(time);
      return date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    }
    return time.substring(0, 5);
  }

  formatNearestDate(dateStr: string): string {
    const date = new Date(dateStr.substring(0, 10) + 'T00:00:00');
    return date.toLocaleDateString('fr-FR', { weekday: 'short', day: 'numeric', month: 'short' });
  }

  selectSlot(slot: TimeSlot): void {
    if (!this.isSlotInPast(slot.startTime)) {
      this.selectedSlot = slot;
    }
  }

  private isSlotInPast(startTime: string, dateOverride?: string): boolean {
    const now = new Date();
    if (startTime.includes('T')) {
      return new Date(startTime) < now;
    }
    // Format HH:mm — combine with dateOverride or selectedDate
    const dateStr = dateOverride || this.selectedDate;
    if (!dateStr) return false;
    const [h, m] = startTime.split(':').map(Number);
    const d = new Date(dateStr + 'T00:00:00');
    d.setHours(h, m, 0, 0);
    return d < now;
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

  trackById = (i: number, item: { id: string }) => item.id;
}
