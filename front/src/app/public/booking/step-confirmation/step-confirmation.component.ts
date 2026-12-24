import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';
import { AuthService } from '../../../core/services/auth.service';
import { bikeTypeLabel } from '../../../core/models/bike-types';
import { GarageService } from '../../../core/services/garage.service';
import { GaragePublic } from '../../../core/models/garage.model';

@Component({
  selector: 'app-step-confirmation',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './step-confirmation.component.html',
  styleUrl: './step-confirmation.component.scss'
})
export class StepConfirmationComponent implements OnInit {
  readonly bikeTypeLabel = bikeTypeLabel;
  slug = '';
  isLoggedIn = false;
  garage: GaragePublic | null = null;
  servicePrice: number | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService,
    private authService: AuthService,
    private garageService: GarageService
  ) {}

  /** L'atelier confirme lui-même, sauf s'il a choisi la confirmation automatique. */
  get isConfirmed(): boolean {
    return this.bookingState.state.appointmentStatus === 'CONFIRMED';
  }

  get garageAddress(): string {
    if (!this.garage) return '';
    const town = [this.garage.zipCode, this.garage.city].filter(Boolean).join(' ');
    return [this.garage.addressLine1, town].filter(Boolean).join(', ');
  }

  get mapsUrl(): string {
    return 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(this.garageAddress);
  }

  formatPrice(price: number): string {
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(price);
  }

  /** Fichier .ics généré dans le navigateur : le client ajoute le rendez-vous à son agenda. */
  downloadCalendarFile(): void {
    const state = this.bookingState.state;
    const slot = state.selectedSlot;
    if (!slot) return;
    // Heure murale de l'atelier, en Europe/Paris : juste quel que soit le fuseau du téléphone.
    const start = this.wallTime(state.selectedDate, slot.startTime);
    const end = this.wallTime(state.selectedDate, slot.endTime);
    const stamp = new Date().toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '');
    const esc = (v: string) => (v || '').replace(/\\/g, '\\\\').replace(/;/g, '\\;').replace(/,/g, '\\,').replace(/\n/g, '\\n');
    const garageName = state.garageName || this.garage?.name || '';
    const lines = [
      'BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Mon Petit Atelier//Rendez-vous//FR', 'METHOD:PUBLISH',
      'BEGIN:VEVENT',
      `UID:${state.appointmentId || start}@monpetitatelier.app`,
      `DTSTAMP:${stamp}`,
      `DTSTART;TZID=Europe/Paris:${start}`,
      `DTEND;TZID=Europe/Paris:${end}`,
      `SUMMARY:${esc(state.serviceName + ' - ' + garageName)}`,
      ...(this.garageAddress ? [`LOCATION:${esc(this.garageAddress)}`] : []),
      `DESCRIPTION:${esc(this.isConfirmed ? 'Rendez-vous confirmé.' : 'Demande en attente de confirmation par l\'atelier.')}`,
      'END:VEVENT', 'END:VCALENDAR', ''
    ];
    const blob = new Blob([lines.join('\r\n')], { type: 'text/calendar;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'rendez-vous.ics';
    link.click();
    URL.revokeObjectURL(url);
  }

  /** « 20261127T080000 » à partir de la date choisie et d'une heure « 08:00 » ou ISO locale. */
  private wallTime(date: string, time: string): string {
    const iso = time?.includes('T') ? time : `${date}T${(time || '00:00').substring(0, 5)}:00`;
    return iso.substring(0, 19).replace(/[-:]/g, '');
  }

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    this.isLoggedIn = this.authService.isClient();

    this.bookingState.open(this.slug);
    if (!this.bookingState.state.confirmed) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    this.garageService.getPublicGarage(this.slug).subscribe({
      next: (garage) => {
        this.garage = garage;
        const service = garage.services?.find(s => s.id === this.bookingState.state.serviceId);
        this.servicePrice = service?.estimatedPrice ? service.estimatedPrice : null;
      },
      error: () => {}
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

  goToPortal(): void {
    this.bookingState.reset();
    this.router.navigate(['/mon-espace/rendez-vous']);
  }

  goToGarage(): void {
    this.bookingState.reset();
    this.router.navigate(['/garage', this.slug]);
  }
}
