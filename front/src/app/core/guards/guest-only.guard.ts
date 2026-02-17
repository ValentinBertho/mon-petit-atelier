import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const guestOnlyGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    return true;
  }

  const role = authService.getCurrentUser()?.role;
  if (role === 'CLIENT') {
    return router.createUrlTree(['/mon-espace']);
  }
  if (role === 'ADMIN') {
    return router.createUrlTree(['/admin/dashboard']);
  }
  return router.createUrlTree(['/dashboard']);
};
