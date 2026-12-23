import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule, DOCUMENT } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { DomSanitizer, Meta, SafeResourceUrl, Title } from '@angular/platform-browser';
import { GarageService } from '../../core/services/garage.service';
import { GaragePublic, GarageServiceModel } from '../../core/models/garage.model';
import { Availability } from '../../core/models/appointment.model';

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
  error = false;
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

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private garageService = inject(GarageService);
  private titleService = inject(Title);
  private metaService = inject(Meta);
  private sanitizer = inject(DomSanitizer);
  private document = inject(DOCUMENT);

  private jsonLdScript: HTMLScriptElement | null = null;

  private dayOrder: Record<string, number> = {
    'MONDAY': 1, 'TUESDAY': 2, 'WEDNESDAY': 3, 'THURSDAY': 4,
    'FRIDAY': 5, 'SATURDAY': 6, 'SUNDAY': 7
  };

  private dayLabels: Record<string, string> = {
    'MONDAY': 'Lundi', 'TUESDAY': 'Mardi', 'WEDNESDAY': 'Mercredi',
    'THURSDAY': 'Jeudi', 'FRIDAY': 'Vendredi', 'SATURDAY': 'Samedi', 'SUNDAY': 'Dimanche'
  };

  ngOnInit(): void {
    this.slug = this.route.snapshot.paramMap.get('slug') || '';
    if (this.slug) {
      this.loadGarage();
    } else {
      this.error = true;
      this.loading = false;
    }
  }

  ngOnDestroy(): void {
    // Clean up injected tags when navigating away
    this.metaService.removeTag('name="description"');
    this.metaService.removeTag('property="og:title"');
    this.metaService.removeTag('property="og:description"');
    this.metaService.removeTag('property="og:url"');
    this.metaService.removeTag('property="og:type"');
    this.metaService.removeTag('property="og:image"');
    this.metaService.removeTag('name="twitter:card"');
    this.metaService.removeTag('name="twitter:title"');
    this.metaService.removeTag('name="twitter:description"');
    this.metaService.removeTag('name="twitter:image"');
    if (this.jsonLdScript) {
      this.jsonLdScript.remove();
    }
    this.titleService.setTitle('Mon Petit Atelier');
  }

  private loadGarage(): void {
    this.garageService.getPublicGarage(this.slug).subscribe({
      next: (garage) => {
        this.garage = garage;
        this.loading = false;
        this.setSeoTags(garage);
      },
      error: () => {
        this.error = true;
        this.loading = false;
      }
    });
  }

  private setSeoTags(garage: GaragePublic): void {
    const city = garage.city ? ` à ${garage.city}` : '';
    const pageTitle = `${garage.name} - Garage automobile${city} | Mon Petit Atelier`;
    const description = garage.description
      ? garage.description.substring(0, 160)
      : `${garage.name} - Réservez votre rendez-vous en ligne${city}. Services auto, devis gratuit, prise en charge rapide.`;
    const pageUrl = this.document.location.href;

    // HTML title
    this.titleService.setTitle(pageTitle);

    // Standard meta
    this.metaService.updateTag({ name: 'description', content: description });

    // Open Graph
    this.metaService.updateTag({ property: 'og:title', content: pageTitle });
    this.metaService.updateTag({ property: 'og:description', content: description });
    this.metaService.updateTag({ property: 'og:url', content: pageUrl });
    this.metaService.updateTag({ property: 'og:type', content: 'local.business' });
    if (garage.logoUrl) {
      this.metaService.updateTag({ property: 'og:image', content: garage.logoUrl });
    }

    // Twitter Card
    this.metaService.updateTag({ name: 'twitter:card', content: 'summary' });
    this.metaService.updateTag({ name: 'twitter:title', content: pageTitle });
    this.metaService.updateTag({ name: 'twitter:description', content: description });
    if (garage.logoUrl) {
      this.metaService.updateTag({ name: 'twitter:image', content: garage.logoUrl });
    }

    // JSON-LD structured data (LocalBusiness)
    this.injectJsonLd(garage, description);
  }

  private injectJsonLd(garage: GaragePublic, description: string): void {
    const schema: Record<string, unknown> = {
      '@context': 'https://schema.org',
      '@type': 'AutoRepair',
      'name': garage.name,
      'description': description,
      'url': this.document.location.href,
      'telephone': garage.phone || undefined,
      'email': garage.email || undefined,
      'image': garage.logoUrl || undefined,
      'address': garage.addressLine1 ? {
        '@type': 'PostalAddress',
        'streetAddress': garage.addressLine1,
        'postalCode': garage.zipCode,
        'addressLocality': garage.city,
        'addressCountry': 'FR'
      } : undefined,
      'openingHoursSpecification': this.sortedAvailabilities.map(a => ({
        '@type': 'OpeningHoursSpecification',
        'dayOfWeek': `https://schema.org/${this.capitalize(a.dayOfWeek.toLowerCase())}`,
        'opens': this.formatTime(a.startTime),
        'closes': this.formatTime(a.endTime)
      }))
    };

    // Remove undefined values
    Object.keys(schema).forEach(k => schema[k] === undefined && delete schema[k]);

    if (this.jsonLdScript) {
      this.jsonLdScript.remove();
    }
    this.jsonLdScript = this.document.createElement('script');
    this.jsonLdScript.type = 'application/ld+json';
    this.jsonLdScript.text = JSON.stringify(schema);
    this.document.head.appendChild(this.jsonLdScript);
  }

  private capitalize(s: string): string {
    return s.charAt(0).toUpperCase() + s.slice(1);
  }

  get activeServices(): GarageServiceModel[] {
    return this.garage?.services?.filter(s => s.active) || [];
  }

  get sortedAvailabilities(): Availability[] {
    if (!this.garage?.availabilities) return [];
    return [...this.garage.availabilities]
      .filter(a => a.active)
      .sort((a, b) => (this.dayOrder[a.dayOfWeek] || 0) - (this.dayOrder[b.dayOfWeek] || 0));
  }

  getDayLabel(day: string): string {
    return this.dayLabels[day] || day;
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

  formatTime(time: string): string {
    return time.substring(0, 5);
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

  isToday(dayOfWeek: string): boolean {
    const days = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    return days[new Date().getDay()] === dayOfWeek;
  }

  getMapsUrl(): string {
    if (!this.garage) return '#';
    const query = encodeURIComponent(`${this.garage.addressLine1}, ${this.garage.zipCode} ${this.garage.city}`);
    return `https://maps.google.com/maps?q=${query}`;
  }

  getMapsEmbedUrl(): SafeResourceUrl {
    if (!this.garage?.addressLine1) return '';
    const q = encodeURIComponent(`${this.garage.addressLine1}, ${this.garage.zipCode} ${this.garage.city}`);
    return this.sanitizer.bypassSecurityTrustResourceUrl(`https://maps.google.com/maps?q=${q}&output=embed`);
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

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
}
