import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, catchError, of, tap } from 'rxjs';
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
  /** Créneaux impossibles à charger : à ne pas confondre avec « plus de place ». */
  loadError = false;
  minDate = '';
  /** Pourquoi le client revient ici : sa place vient d'être prise, ou n'est plus gardée. */
  notice = '';

  nearestSlots: NearestSlot[] = [];
  nearestLoading = false;

  /** Premiers créneaux libres, montrés d'emblée : un client pressé n'a pas à chercher une date. */
  firstSlots: NearestSlot[] = [];
  firstLoading = false;
  /** Bandeau des 14 prochains jours (le sélecteur de date reste là pour aller plus loin). */
  days: { date: string; weekday: string; day: string; month: string }[] = [];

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

    this.minDate = this.toIsoDate(new Date());

    this.bookingState.open(this.slug);
    const state = this.bookingState.state;
    if (state.confirmed) {
      this.router.navigate(['/garage', this.slug, 'book', 'confirmation'], { replaceUrl: true });
      return;
    }
    if (!state.serviceId) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    this.notice = history.state?.notice ?? '';
    this.days = this.buildDays(14);
    this.selectedDate = state.selectedDate >= this.minDate ? state.selectedDate : '';
    this.firstLoading = true;
    this.releaseHold().subscribe(() => this.loadAll());
  }

  /** Le créneau que le client retient lui-même lui paraîtrait pris : il est rendu avant la recherche. */
  private releaseHold(): Observable<unknown> {
    const { sessionToken } = this.bookingState.state;
    if (!sessionToken) return of(null);
    return this.appointmentService.releasePublicSlot(this.slug, sessionToken).pipe(
      tap(() => this.bookingState.update({ sessionToken: '', holdExpiresAt: 0 })),
      catchError(() => of(null))
    );
  }

  loadAll(): void {
    this.loadError = false;
    if (this.selectedDate) this.loadSlots();
    this.loadFirstSlots();
  }

  /** Plus rien de libre dans les 30 jours que l'API regarde. */
  get isFull(): boolean {
    return !this.firstLoading && !this.loadError && this.firstSlots.length === 0;
  }

  private buildDays(count: number): { date: string; weekday: string; day: string; month: string }[] {
    const result = [];
    const d = new Date();
    for (let i = 0; i < count; i++) {
      result.push({
        date: this.toIsoDate(d),
        weekday: i === 0 ? 'Auj.' : i === 1 ? 'Dem.' : d.toLocaleDateString('fr-FR', { weekday: 'short' }).replace('.', ''),
        day: String(d.getDate()),
        month: d.toLocaleDateString('fr-FR', { month: 'short' }).replace('.', '')
      });
      d.setDate(d.getDate() + 1);
    }
    return result;
  }

  private toIsoDate(d: Date): string {
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }

  /** L'API cherche après la date demandée : on lui donne hier pour partir d'aujourd'hui. */
  private loadFirstSlots(): void {
    const yesterday = new Date();
    yesterday.setDate(yesterday.getDate() - 1);
    this.firstLoading = true;
    this.appointmentService.getNearestPublicSlots(
      this.slug, this.toIsoDate(yesterday), this.bookingState.state.serviceId, 6
    ).subscribe({
      next: (nearest) => {
        this.firstSlots = nearest.filter(n => !this.isSlotInPast(n.startTime, n.date?.substring(0, 10)));
        this.firstLoading = false;
        if (!this.selectedDate && this.firstSlots.length > 0) {
          this.selectedDate = this.firstSlots[0].date.substring(0, 10);
          this.loadSlots();
        }
      },
      error: () => {
        this.firstLoading = false;
        this.loadError = true;
      }
    });
  }

  selectDay(date: string): void {
    if (date === this.selectedDate) return;
    this.selectedDate = date;
    this.onDateChange();
  }

  isFirstSelected(n: NearestSlot): boolean {
    return this.selectedDate === n.date?.substring(0, 10) && this.selectedSlot?.startTime === n.startTime;
  }

  pickFirstSlot(n: NearestSlot): void {
    this.selectedDate = n.date.substring(0, 10);
    this.selectedSlot = { startTime: n.startTime, endTime: n.endTime, available: true };
    this.loadSlots();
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
        const seen = new Set<string>();
        this.slots = slots.filter(s => {
          if (!s.available) return false;
          if (seen.has(s.startTime)) return false;
          if (this.isSlotInPast(s.startTime)) return false;
          seen.add(s.startTime);
          return true;
        });
        const previous = this.bookingState.state.selectedSlot?.startTime;
        this.selectedSlot ??= this.slots.find(s => s.startTime === previous) ?? null;
        this.loading = false;
        this.slotsLoaded = true;
        if (this.slots.length === 0) {
          this.loadNearestSlots();
        }
      },
      error: () => {
        this.slots = [];
        this.loading = false;
        this.loadError = true;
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
      // Véhicule et coordonnées déjà donnés (il change seulement d'heure) : on ne les redemande pas.
      const next = this.bookingState.resumeStep === 'client' ? 'client' : 'vehicle';
      this.router.navigate(['/garage', this.slug, 'book', next]);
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

  trackById = (i: number, item: any) => item?.id ?? i;
}
