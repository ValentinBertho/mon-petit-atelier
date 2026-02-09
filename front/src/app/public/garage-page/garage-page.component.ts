import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { GarageService } from '../../core/services/garage.service';
import { GaragePublic, GarageServiceModel } from '../../core/models/garage.model';
import { Availability } from '../../core/models/appointment.model';

@Component({
  selector: 'app-garage-page',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './garage-page.component.html',
  styleUrl: './garage-page.component.scss'
})
export class GaragePageComponent implements OnInit {
  garage: GaragePublic | null = null;
  loading = true;
  error = false;
  slug = '';

  private dayOrder: Record<string, number> = {
    'MONDAY': 1,
    'TUESDAY': 2,
    'WEDNESDAY': 3,
    'THURSDAY': 4,
    'FRIDAY': 5,
    'SATURDAY': 6,
    'SUNDAY': 7
  };

  private dayLabels: Record<string, string> = {
    'MONDAY': 'Lundi',
    'TUESDAY': 'Mardi',
    'WEDNESDAY': 'Mercredi',
    'THURSDAY': 'Jeudi',
    'FRIDAY': 'Vendredi',
    'SATURDAY': 'Samedi',
    'SUNDAY': 'Dimanche'
  };

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private garageService: GarageService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.snapshot.paramMap.get('slug') || '';
    if (this.slug) {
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
        this.loading = false;
      },
      error: () => {
        this.error = true;
        this.loading = false;
      }
    });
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

  formatTime(time: string): string {
    return time.substring(0, 5);
  }

  formatDuration(minutes: number): string {
    if (minutes < 60) return `${minutes} min`;
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return m > 0 ? `${h}h${m.toString().padStart(2, '0')}` : `${h}h`;
  }

  formatPrice(price: number): string {
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(price);
  }

  navigateToBooking(): void {
    this.router.navigate(['/garage', this.slug, 'book']);
  }
}
