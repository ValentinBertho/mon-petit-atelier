import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

/**
 * Bandeau permanent d'un atelier d'essai : le visiteur sait que rien n'est envoyé pour de vrai,
 * quand l'atelier disparaît, et comment créer le sien.
 */
@Component({
  selector: 'app-demo-banner',
  standalone: true,
  imports: [],
  templateUrl: './demo-banner.component.html',
  styleUrl: './demo-banner.component.scss'
})
export class DemoBannerComponent {
  private authService = inject(AuthService);
  private router = inject(Router);

  get isDemo(): boolean {
    return this.authService.isDemo();
  }

  get expiresLabel(): string {
    const expiresAt = this.authService.getCurrentUser()?.demoExpiresAt;
    if (!expiresAt) return '';
    const date = new Date(expiresAt);
    if (isNaN(date.getTime())) return '';
    const day = date.toLocaleDateString('fr-FR', { weekday: 'long' });
    const time = date.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    return `${day} à ${time}`;
  }

  createRealWorkshop(): void {
    this.authService.logout();
    this.router.navigate(['/inscription']);
  }
}
