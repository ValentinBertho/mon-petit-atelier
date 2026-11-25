import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { BookingStateService } from '../booking-state.service';

@Component({
  selector: 'app-step-otp',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-otp.component.html',
  styleUrl: './step-otp.component.scss'
})
export class StepOtpComponent implements OnInit, OnDestroy {
  currentStep = 5;
  slug = '';

  otpCode = '';
  loading = false;
  errorMessage = '';

  // Countdown timer
  secondsRemaining = 0;
  private countdownInterval?: ReturnType<typeof setInterval>;

  // Resend cooldown
  resendCooldown = 0;
  private resendInterval?: ReturnType<typeof setInterval>;
  resendLoading = false;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public bookingState: BookingStateService,
    private appointmentService: AppointmentService
  ) {}

  ngOnInit(): void {
    this.slug = this.route.parent?.snapshot.paramMap.get('slug')
      || this.route.snapshot.paramMap.get('slug')
      || '';

    const state = this.bookingState.state;

    // Redirect if no session token
    if (!state.sessionToken) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }

    // Start expiry countdown
    if (state.holdExpiresAt) {
      const expiryDate = this.parseExpiryDate(state.holdExpiresAt);
      if (expiryDate) {
        this.startCountdown(expiryDate);
      } else {
        this.errorMessage = 'Session invalide. Veuillez recommencer la réservation.';
      }
    }
  }

  ngOnDestroy(): void {
    clearInterval(this.countdownInterval);
    clearInterval(this.resendInterval);
  }

  get isOtpValid(): boolean {
    return this.otpCode.trim().length === 6 && /^\d{6}$/.test(this.otpCode.trim());
  }

  get isExpired(): boolean {
    return this.secondsRemaining <= 0;
  }

  get formattedCountdown(): string {
    const m = Math.floor(this.secondsRemaining / 60);
    const s = this.secondsRemaining % 60;
    return `${m}:${s.toString().padStart(2, '0')}`;
  }

  private parseExpiryDate(value: string): Date | null {
    if (!value) return null;
    // Truncate sub-millisecond digits (e.g. Java nanoseconds) to max 3 decimal places
    // so Safari/iOS doesn't return NaN from new Date()
    const truncated = value.replace(/(\.\d{3})\d+/, '$1');
    const hasTimezone = /[zZ]|[+-]\d{2}:?\d{2}$/.test(truncated);
    const normalized = hasTimezone ? truncated : `${truncated}Z`;
    const parsed = new Date(normalized);
    return Number.isNaN(parsed.getTime()) ? null : parsed;
  }

  private startCountdown(expiresAt: Date): void {
    const tick = () => {
      const diffMs = expiresAt.getTime() - Date.now();
      this.secondsRemaining = Math.max(0, Math.floor(diffMs / 1000));
      if (this.secondsRemaining <= 0) clearInterval(this.countdownInterval);
    };
    tick();
    this.countdownInterval = setInterval(tick, 1000);
  }

  submitOtp(): void {
    if (!this.isOtpValid || this.loading || this.isExpired) return;

    this.loading = true;
    this.errorMessage = '';

    const state = this.bookingState.state;
    this.appointmentService.confirmPublicBooking(this.slug, {
      sessionToken: state.sessionToken,
      otpCode: this.otpCode.trim()
    }).subscribe({
      next: (appointment) => {
        this.bookingState.update({
          confirmed: true,
          appointmentId: appointment?.id || '',
          appointmentStatus: appointment?.status || ''
        });
        this.router.navigate(['/garage', this.slug, 'book', 'confirmation']);
      },
      error: (err) => {
        this.errorMessage = err.error?.message || 'Code incorrect ou expiré.';
        this.otpCode = '';
        this.loading = false;
      }
    });
  }

  resendOtp(): void {
    if (this.resendCooldown > 0 || this.resendLoading) return;

    this.resendLoading = true;
    this.appointmentService.resendPublicOtp(this.slug, this.bookingState.state.sessionToken).subscribe({
      next: () => {
        this.resendLoading = false;
        this.errorMessage = '';
        // Reset expiry to +10 minutes from now
        const newExpiry = new Date(Date.now() + 10 * 60 * 1000);
        this.bookingState.update({ holdExpiresAt: newExpiry.toISOString() });
        this.startCountdown(newExpiry);
        // Cooldown 60s before next resend
        this.resendCooldown = 60;
        this.resendInterval = setInterval(() => {
          this.resendCooldown--;
          if (this.resendCooldown <= 0) clearInterval(this.resendInterval);
        }, 1000);
      },
      error: (err) => {
        this.errorMessage = err.error?.message || 'Impossible de renvoyer le code. Veuillez recommencer.';
        this.resendLoading = false;
      }
    });
  }

  startOver(): void {
    this.bookingState.update({ sessionToken: '', holdExpiresAt: '' });
    this.router.navigate(['/garage', this.slug, 'book', 'slot']);
  }
}
