import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { BookingStateService } from '../booking-state.service';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-step-client',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-client.component.html',
  styleUrl: './step-client.component.scss'
})
export class StepClientComponent implements OnInit {
  private authService = inject(AuthService);

  currentStep = 4;
  slug = '';

  firstName = '';
  lastName = '';
  email = '';
  phone = '';
  clientNotes = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    // Redirect if previous steps not completed
    if (!this.bookingState.state.registrationNumber) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    // Restore values if already filled
    const state = this.bookingState.state;
    if (state.firstName) {
      this.firstName = state.firstName;
      this.lastName = state.lastName;
      this.email = state.email;
      this.phone = state.phone;
      this.clientNotes = state.clientNotes;
    } else {
      // Pre-fill with logged-in user data if available
      const currentUser = this.authService.getCurrentUser();
      if (currentUser && currentUser.role === 'CLIENT') {
        this.firstName = currentUser.firstName || '';
        this.lastName = currentUser.lastName || '';
        this.email = currentUser.email || '';
        // Phone is not available in AuthResponse, user will need to fill it
      }
    }
  }

  get isValid(): boolean {
    return this.firstName.trim().length > 0
      && this.lastName.trim().length > 0
      && this.email.trim().length > 0
      && this.phone.trim().length > 0
      && this.isValidEmail(this.email);
  }

  private isValidEmail(email: string): boolean {
    const re = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return re.test(email.trim());
  }

  goNext(): void {
    if (this.isValid) {
      this.bookingState.update({
        firstName: this.firstName.trim(),
        lastName: this.lastName.trim(),
        email: this.email.trim(),
        phone: this.phone.trim(),
        clientNotes: this.clientNotes.trim()
      });
      this.router.navigate(['/garage', this.slug, 'book', 'confirmation']);
    }
  }

  goBack(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'vehicle']);
  }
}
