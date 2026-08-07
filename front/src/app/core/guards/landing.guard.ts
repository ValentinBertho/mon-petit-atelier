import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { PwaService } from '../services/pwa.service';

/**
 * Garde de la route racine.
 * - Connecté            → tableau de bord
 * - App installée (PWA) → page de connexion : une app lancée depuis l'écran
 *                         d'accueil doit s'ouvrir sur la connexion, pas sur la
 *                         page vitrine marketing
 * - Navigateur          → landing page
 */
export const landingGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const pwaService = inject(PwaService);
  const router = inject(Router);

  if (authService.isLoggedIn()) {
    return router.createUrlTree(['/dashboard']);
  }

  if (pwaService.isStandalone) {
    return router.createUrlTree(['/login']);
  }

  return true;
};
