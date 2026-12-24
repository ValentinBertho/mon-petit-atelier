import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Title } from '@angular/platform-browser';
import { GarageService } from '../../core/services/garage.service';
import { AppointmentService } from '../../core/services/appointment.service';
import { GaragePublic, GarageServiceModel } from '../../core/models/garage.model';
import { DayHours, OpeningStatus, closureNotices, openingStatus, weekHours } from '../../core/opening-hours';
import { BookingStateService } from '../booking/booking-state.service';

@Component({
  selector: 'app-garage-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './garage-page.component.html',
  styleUrl: './garage-page.component.scss'
})
export class GaragePageComponent implements OnInit, OnDestroy {
  garage: GaragePublic | null = null;
  loading = true;
  /** « missing » : ce garage n'existe pas ou plus. « offline » : on ne sait pas, à réessayer. */
  error: 'missing' | 'offline' | null = null;
  slug = '';

  // Contact form
  contactName = '';
  contactEmail = '';
  contactPhone = '';
  contactMessage = '';
  contactWebsite = '';
  private readonly openedAt = Date.now();
  sendingContact = false;
  contactSent = false;
  contactError = '';

  /** Horaires tels qu'ils sont en ce moment, relus chaque minute : la page peut rester ouverte. */
  status: OpeningStatus | null = null;
  week: DayHours[] = [];
  closures: string[] = [];
  private clock?: ReturnType<typeof setInterval>;

  bookingState = inject(BookingStateService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private garageService = inject(GarageService);
  private appointmentService = inject(AppointmentService);
  private titleService = inject(Title);

  ngOnInit(): void {
    this.slug = this.route.snapshot.paramMap.get('slug') || '';
    this.bookingState.open(this.slug);
    this.loadGarage();
  }

  ngOnDestroy(): void {
    clearInterval(this.clock);
    this.titleService.setTitle('Mon Petit Atelier');
  }

  loadGarage(): void {
    this.loading = true;
    this.error = null;
    this.garageService.getPublicGarage(this.slug).subscribe({
      next: (garage) => {
        this.garage = garage;
        this.loading = false;
        // Ce que lisent Google et WhatsApp vient de front/api/garage-page.js.
        this.titleService.setTitle(`${garage.name} · ${this.activityLabel}${garage.city ? ' à ' + garage.city : ''}`);
        this.refreshHours();
        this.clock = setInterval(() => this.refreshHours(), 60_000);
      },
      error: (err) => {
        this.error = err.status === 404 ? 'missing' : 'offline';
        this.loading = false;
      }
    });
  }

  private refreshHours(): void {
    const hours = this.garage?.availabilities ?? [];
    const closures = this.garage?.upcomingClosures ?? [];
    this.status = openingStatus(hours, closures);
    this.week = this.status ? weekHours(hours, closures) : [];
    this.closures = closureNotices(hours, closures);
  }

  get activeServices(): GarageServiceModel[] {
    return this.garage?.services?.filter(s => s.active) || [];
  }

  /** « Garage automobile », « Atelier vélo »… sous le nom de l'atelier. */
  get activityLabel(): string {
    const labels: Record<string, string> = { AUTO: 'Garage automobile', MOTO: 'Atelier moto', CYCLE: 'Atelier vélo', MULTI: 'Garage auto et vélo' };
    return labels[this.garage?.garageType ?? ''] ?? 'Atelier';
  }

  /** Pictogramme d'une prestation selon sa catégorie. */
  iconFor(category?: string | null): string {
    switch (category) {
      case 'BRAKES': return 'brakes';
      case 'TYRES_WHEELS': return 'tyre';
      case 'SERVICING': return 'oil';
      case 'BATTERY_ELECTRICAL': return 'battery';
      case 'DIAGNOSTICS': return 'diag';
      case 'AIR_CONDITIONING': return 'cold';
      case 'DRIVETRAIN': case 'TIMING_BELT': return 'chain';
      default: return 'tool';
    }
  }

  formatDuration(minutes: number | null | undefined): string {
    if (!minutes) return '';
    if (minutes < 60) return `${minutes} min`;
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return m > 0 ? `${h}h${m.toString().padStart(2, '0')}` : `${h}h`;
  }

  formatPrice(price: number | null): string {
    if (price == null) return 'Sur devis';
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(price);
  }

  /** Itinéraire depuis l'endroit où se trouve le client. */
  get directionsUrl(): string {
    const { addressLine1, zipCode, city } = this.garage!;
    return 'https://www.google.com/maps/dir/?api=1&destination=' + encodeURIComponent(`${addressLine1}, ${zipCode} ${city}`);
  }

  getCertificationsList(): string[] {
    if (!this.garage?.certifications) return [];
    return this.garage.certifications.split(',').map(c => c.trim()).filter(c => c.length > 0);
  }

  sendContactForm(): void {
    if (!this.contactName.trim() || !this.contactEmail.trim() || !this.contactMessage.trim()) return;
    this.sendingContact = true;
    this.contactError = '';
    this.garageService.sendContactForm(this.slug, {
      name: this.contactName,
      email: this.contactEmail,
      phone: this.contactPhone || undefined,
      message: this.contactMessage,
      website: this.contactWebsite,
      fillMs: String(Date.now() - this.openedAt)
    }).subscribe({
      next: () => {
        this.sendingContact = false;
        this.contactSent = true;
        this.contactName = '';
        this.contactEmail = '';
        this.contactPhone = '';
        this.contactMessage = '';
      },
      error: () => {
        this.sendingContact = false;
        this.contactError = 'Une erreur est survenue. Veuillez réessayer.';
      }
    });
  }

  shareGarage(): void {
    if (navigator.share) {
      navigator.share({
        title: this.garage?.name || 'Garage en ligne',
        text: `Prenez rendez-vous en ligne chez ${this.garage?.name}`,
        url: window.location.href
      });
    } else {
      navigator.clipboard.writeText(window.location.href);
    }
  }

  navigateToBooking(): void {
    this.router.navigate(['/garage', this.slug, 'book']);
  }

  resumeBooking(): void {
    this.router.navigate(['/garage', this.slug, 'book', this.bookingState.resumeStep]);
  }

  /** Rien ne reste sur l'appareil, et le créneau retenu redevient libre. */
  forgetBooking(): void {
    const { sessionToken } = this.bookingState.state;
    if (sessionToken) this.appointmentService.releasePublicSlot(this.slug, sessionToken).subscribe({ error: () => {} });
    this.bookingState.reset();
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
}
