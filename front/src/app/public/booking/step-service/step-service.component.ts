import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { GarageService } from '../../../core/services/garage.service';
import { GaragePublic, GarageServiceModel } from '../../../core/models/garage.model';
import { BookingStateService } from '../booking-state.service';
import { SpinnerComponent, CardComponent } from '../../../shared/components';

@Component({
  selector: 'app-step-service',
  standalone: true,
  imports: [CommonModule, SpinnerComponent, CardComponent],
  templateUrl: './step-service.component.html',
  styleUrl: './step-service.component.scss'
})
export class StepServiceComponent implements OnInit {
  currentStep = 1;
  garage: GaragePublic | null = null;
  loading = true;
  error = false;
  slug = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private garageService: GarageService,
    public bookingState: BookingStateService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';
    if (this.slug) {
      this.bookingState.open(this.slug);
      if (this.bookingState.state.confirmed) this.bookingState.reset();
      this.loadGarage();
    } else {
      this.error = true;
      this.loading = false;
    }
  }

  private loadGarage(): void {
    this.garageService.getPublicGarage(this.slug).subscribe({
      next: (garage) => {
        this.garage = garage;
        this.bookingState.update({
          garageName: garage.name,
          garageType: garage.garageType || '',
          garagePhone: garage.phone || ''
        });
        this.loading = false;
      },
      error: () => {
        this.error = true;
        this.loading = false;
      }
    });
  }

  get activeServices(): GarageServiceModel[] {
    if (!this.garage?.bookingEnabled) return [];
    return this.garage.services?.filter(s => s.active) || [];
  }

  formatDuration(minutes: number): string {
    if (minutes < 60) return `${minutes} min`;
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return m > 0 ? `${h}h${m.toString().padStart(2, '0')}` : `${h}h`;
  }

  formatPrice(price: number | null): string {
    if (price == null) return 'Sur devis';
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(price);
  }

  selectService(service: GarageServiceModel): void {
    const state = this.bookingState.state;
    this.bookingState.update({
      selectedSlot: service.id === state.serviceId ? state.selectedSlot : null,
      serviceId: service.id,
      serviceName: service.name,
      serviceDuration: service.durationMinutes
    });
    this.router.navigate(['/garage', this.slug, 'book', 'slot']);
  }
}
