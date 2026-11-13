import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';
import { AuthService } from '../../../core/services/auth.service';
import { bikeTypeLabel } from '../../../core/models/bike-types';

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

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    this.isLoggedIn = this.authService.isLoggedIn();

    if (!this.bookingState.state.confirmed) {
      this.router.navigate(['/garage', this.slug, 'book']);
    }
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
}
