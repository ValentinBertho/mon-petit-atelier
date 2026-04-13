import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router, RouterStateSnapshot } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const clientGuard: CanActivateFn = (_route: ActivatedRouteSnapshot, state: RouterStateSnapshot) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isLoggedIn() && authService.getCurrentUser()?.role === 'CLIENT') {
    return true;
  }

  // Preserve the intended URL so the magic-link handler can redirect back after auth
  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};
