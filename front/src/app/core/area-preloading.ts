import { Injectable, inject } from '@angular/core';
import { PreloadingStrategy, Route, Router } from '@angular/router';
import { EMPTY, Observable } from 'rxjs';
import { AuthService } from './services/auth.service';

/** Premier segment d'adresse des pages ouvertes sans compte, et de l'espace client. */
const OUTSIDE_WORKSHOP = ['', 'inscription', 'cgu', 'legal', 'login', 'desinscription', 'magic-link', 'acces-client',
  'register', 'register-mechanic', 'auth', 'garage', 'mon-espace', 'admin'];

/**
 * Charge en arrière-plan les écrans où la personne ira, et eux seuls : l'atelier entier pour qui y
 * travaille, la réservation pour qui regarde la page d'un garage.
 */
@Injectable({ providedIn: 'root' })
export class AreaPreloading implements PreloadingStrategy {
  private router = inject(Router);
  private authService = inject(AuthService);
  private areas = new Map<Route, string>();

  constructor() {
    this.router.config.forEach(route => this.mark(route, (route.path ?? '').split('/')[0]));
  }

  private mark(route: Route, area: string): void {
    this.areas.set(route, area);
    route.children?.forEach(child => this.mark(child, area));
  }

  preload(route: Route, load: () => Observable<unknown>): Observable<unknown> {
    return this.isUseful(this.areas.get(route) ?? '') ? load() : EMPTY;
  }

  private isUseful(area: string): boolean {
    switch (this.authService.getCurrentUser()?.role) {
      case 'ADMIN':
        return area === 'admin';
      case 'CLIENT':
        return area === 'mon-espace' || area === 'garage';
      case 'GARAGE_OWNER':
      case 'MECHANIC':
        return !OUTSIDE_WORKSHOP.includes(area);
      default:
        return this.router.url.startsWith('/garage/') ? area === 'garage' : area === 'login' || area === 'inscription';
    }
  }
}
