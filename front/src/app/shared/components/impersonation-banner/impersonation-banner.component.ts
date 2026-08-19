import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { Subscription, interval } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../toast/toast.service';

/**
 * Bandeau permanent affiché pendant une session « voir en tant que ».
 *
 * <p>Il est volontairement voyant : le risque introduit par l'usurpation n'est pas technique, il
 * est humain — un administrateur qui oublie qu'il agit sous une autre identité modifie les données
 * d'un vrai atelier en croyant tester. Le compte à rebours évite que l'expiration du jeton
 * (30 minutes, non renouvelable) ressemble à une déconnexion inexpliquée.
 */
@Component({
  selector: 'app-impersonation-banner',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './impersonation-banner.component.html',
  styleUrl: './impersonation-banner.component.scss'
})
export class ImpersonationBannerComponent implements OnInit, OnDestroy {
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  stopping = false;
  remaining = '';
  private timer?: Subscription;
  private userSub?: Subscription;

  get isImpersonating(): boolean {
    return this.authService.isImpersonating();
  }

  get target() {
    return this.authService.getCurrentUser();
  }

  ngOnInit(): void {
    this.userSub = this.authService.currentUser$.subscribe(() => this.startCountdown());
    this.startCountdown();
  }

  ngOnDestroy(): void {
    this.timer?.unsubscribe();
    this.userSub?.unsubscribe();
  }

  /**
   * Referme l'observation. C'est le serveur qui ré-émet un jeton administrateur, après avoir
   * revérifié que le compte est toujours actif et toujours ADMIN — aucun jeton admin n'est
   * conservé côté navigateur pendant la session.
   */
  stop(): void {
    if (this.stopping) return;
    this.stopping = true;
    this.authService.stopImpersonation().subscribe({
      next: () => {
        this.stopping = false;
        this.toastService.success('Retour à votre compte administrateur');
        this.router.navigate(['/admin/users']);
      },
      error: () => {
        // Jeton expiré ou révoqué : il n'y a plus de session à refermer proprement.
        this.stopping = false;
        this.authService.logout();
        this.toastService.error("Session d'observation expirée — reconnectez-vous.");
        this.router.navigate(['/login']);
      }
    });
  }

  private startCountdown(): void {
    this.timer?.unsubscribe();
    if (!this.isImpersonating) {
      this.remaining = '';
      return;
    }
    const tick = () => {
      const expiresAt = this.target?.impersonationExpiresAt;
      if (!expiresAt) { this.remaining = ''; return; }
      const left = Math.max(0, expiresAt - Date.now());
      const minutes = Math.floor(left / 60000);
      const seconds = Math.floor((left % 60000) / 1000);
      this.remaining = `${minutes}:${seconds.toString().padStart(2, '0')}`;
    };
    tick();
    this.timer = interval(1000).subscribe(tick);
  }
}
