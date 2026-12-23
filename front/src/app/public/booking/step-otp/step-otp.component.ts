import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AppointmentService } from '../../../core/services/appointment.service';
import { GarageService } from '../../../core/services/garage.service';
import { BookingStateService } from '../booking-state.service';

/** Clé où index.html range le jeton et le code du lien reçu par e-mail, retirés de l'adresse. */
const LINK_KEY = 'mpa-booking-link';

@Component({
  selector: 'app-step-otp',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './step-otp.component.html',
  styleUrl: './step-otp.component.scss'
})
export class StepOtpComponent implements OnInit, OnDestroy {
  bookingState = inject(BookingStateService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private appointmentService = inject(AppointmentService);
  private garageService = inject(GarageService);

  slug = '';
  otpCode = '';
  loading = false;
  errorMessage = '';

  /** Ouverture depuis l'e-mail, sur un appareil qui ne connaît pas encore cette réservation. */
  loadingLink = false;
  /** Le lien ne mène plus à rien : réservation abandonnée, ou annulée en changeant de créneau. */
  linkGone = false;

  secondsRemaining = 0;
  private countdownInterval?: ReturnType<typeof setInterval>;
  /** Pourquoi un nouveau code est nécessaire, quand c'est l'API qui le dit. */
  expiredMessage = '';

  resendCooldown = 0;
  private resendInterval?: ReturnType<typeof setInterval>;
  resendLoading = false;

  ngOnInit(): void {
    this.slug = this.route.snapshot.paramMap.get('slug') || '';
    this.bookingState.open(this.slug);

    const link = this.takeLink();
    const state = this.bookingState.state;
    if (link && link.token !== state.sessionToken) {
      this.openLink(link.token, link.code);
      return;
    }
    if (state.confirmed) {
      this.goToConfirmation();
      return;
    }
    if (!state.sessionToken) {
      this.router.navigate(['/garage', this.slug, 'book']);
      return;
    }
    this.otpCode = link?.code ?? '';
    this.startCountdown();
  }

  ngOnDestroy(): void {
    clearInterval(this.countdownInterval);
    clearInterval(this.resendInterval);
  }

  private takeLink(): { token: string; code: string } | null {
    const params = new URLSearchParams(sessionStorage.getItem(LINK_KEY) ?? location.hash.slice(1));
    sessionStorage.removeItem(LINK_KEY);
    const token = params.get('t');
    return token ? { token, code: params.get('c') ?? '' } : null;
  }

  private openLink(token: string, code: string): void {
    this.loadingLink = true;
    this.appointmentService.getPublicBookingStatus(this.slug, token).subscribe({
      next: (status) => {
        if (this.bookingState.state.confirmed) this.bookingState.reset();
        this.bookingState.update({
          serviceId: status.serviceId,
          serviceName: status.serviceName,
          selectedDate: status.startTime.substring(0, 10),
          selectedSlot: { startTime: status.startTime, endTime: status.endTime }
        });
        this.bookingState.hold({ sessionToken: token, email: status.email, expiresInSeconds: status.expiresInSeconds });
        this.otpCode = code;
        this.loadingLink = false;
        this.startCountdown();
        this.loadGarageName();
      },
      error: () => {
        this.loadingLink = false;
        // Le lien d'un premier e-mail ne doit pas faire oublier la réservation en cours ici.
        if (this.bookingState.state.sessionToken && !this.bookingState.state.confirmed) {
          this.startCountdown();
        } else {
          this.linkGone = true;
          this.loadGarageName();
        }
      }
    });
  }

  private loadGarageName(): void {
    if (this.bookingState.state.garageName) return;
    this.garageService.getPublicGarage(this.slug).subscribe({
      next: (garage) => this.bookingState.update({
        garageName: garage.name, garageType: garage.garageType || '', garagePhone: garage.phone || ''
      }),
      error: () => {}
    });
  }

  get isOtpValid(): boolean {
    return /^\d{6}$/.test(this.otpCode.trim());
  }

  get isExpired(): boolean {
    return !!this.expiredMessage || this.secondsRemaining <= 0;
  }

  get formattedCountdown(): string {
    const m = Math.floor(this.secondsRemaining / 60);
    const s = this.secondsRemaining % 60;
    return `${m}:${s.toString().padStart(2, '0')}`;
  }

  private startCountdown(): void {
    clearInterval(this.countdownInterval);
    this.expiredMessage = '';
    const tick = () => {
      this.secondsRemaining = Math.max(0, Math.round((this.bookingState.state.holdExpiresAt - Date.now()) / 1000));
      if (this.secondsRemaining === 0) clearInterval(this.countdownInterval);
    };
    tick();
    this.countdownInterval = setInterval(tick, 1000);
  }

  submitOtp(): void {
    if (!this.isOtpValid || this.loading) return;

    this.loading = true;
    this.errorMessage = '';
    this.appointmentService.confirmPublicBooking(this.slug, {
      sessionToken: this.bookingState.state.sessionToken,
      otpCode: this.otpCode.trim()
    }).subscribe({
      next: (appointment) => {
        this.bookingState.update({
          confirmed: true,
          appointmentId: appointment?.id || '',
          appointmentStatus: appointment?.status || ''
        });
        this.goToConfirmation();
      },
      error: (err) => {
        this.loading = false;
        const message = err.error?.message || err.error?.error;
        switch (err.status) {
          case 400:
            this.errorMessage = message || 'Code incorrect.';
            this.otpCode = '';
            break;
          case 409:
            this.backToSlots(message);
            break;
          case 410:
            this.expiredMessage = message;
            this.otpCode = '';
            break;
          default:
            // Rien n'est perdu : le même code, renvoyé deux fois, ne crée qu'un rendez-vous.
            this.errorMessage = message || 'Pas de réponse. Vérifiez votre connexion et appuyez de nouveau : votre place est gardée.';
        }
      }
    });
  }

  resendOtp(): void {
    if (this.resendCooldown > 0 || this.resendLoading) return;

    this.resendLoading = true;
    this.errorMessage = '';
    this.appointmentService.resendPublicOtp(this.slug, this.bookingState.state.sessionToken).subscribe({
      next: (response) => {
        this.resendLoading = false;
        this.otpCode = '';
        this.bookingState.hold(response);
        this.startCountdown();
        this.startResendCooldown();
      },
      error: (err) => {
        this.resendLoading = false;
        const message = err.error?.message || err.error?.error;
        if (err.status === 409 || err.status === 410) {
          this.backToSlots(message);
        } else {
          this.errorMessage = message || 'Le code n\'est pas parti. Vérifiez votre connexion et réessayez.';
        }
      }
    });
  }

  private startResendCooldown(): void {
    clearInterval(this.resendInterval);
    this.resendCooldown = 60;
    this.resendInterval = setInterval(() => {
      this.resendCooldown--;
      if (this.resendCooldown <= 0) clearInterval(this.resendInterval);
    }, 1000);
  }

  /** La place est partie : le client en choisit une autre, ce qu'il a saisi reste. */
  private backToSlots(notice?: string): void {
    this.router.navigate(['/garage', this.slug, 'book', 'slot'], { state: { notice } });
  }

  changeSlot(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'slot']);
  }

  correctEmail(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'client']);
  }

  startAgain(): void {
    this.router.navigate(['/garage', this.slug, 'book']);
  }

  private goToConfirmation(): void {
    this.router.navigate(['/garage', this.slug, 'book', 'confirmation'], { replaceUrl: true });
  }
}
