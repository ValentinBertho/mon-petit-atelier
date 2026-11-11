import { inject } from '@angular/core';
import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, throwError, EMPTY } from 'rxjs';
import { ToastService } from '../../shared/components/toast/toast.service';
import { AuthService } from '../services/auth.service';

// Endpoints whose errors are handled at component level — no global toast
const SILENT_PATTERNS = [
  '/auth/login',
  '/auth/mfa/',
  '/auth/register',
  '/auth/forgot-password',
  '/auth/reset-password',
  '/public/magic-link',
  '/public/unsubscribe',
  '/public/otp',
  '/public/booking/hold',
  // Jeton SSE : l'échec est déjà géré par le service (repli sur le polling), pas de toast.
  '/auth/sse-token',
];

function isSilent(url: string): boolean {
  return SILENT_PATTERNS.some(p => url.includes(p));
}

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toastService = inject(ToastService);
  const authService = inject(AuthService);
  const router = inject(Router);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (isSilent(req.url)) {
        return throwError(() => error);
      }

      if (error.status === 0) {
        toastService.error('Erreur réseau — vérifiez votre connexion internet.');
        return throwError(() => error);
      }

      if (error.status === 401) {
        authService.logout();
        toastService.error('Session expirée — veuillez vous reconnecter.');
        router.navigate(['/login']);
        return EMPTY;
      }

      if (error.status === 403) {
        // Le garde-fou d'usurpation explique pourquoi l'action est bloquée — le message serveur
        // est plus utile qu'un « Accès refusé » générique.
        toastService.error(error.error?.message || 'Accès refusé.');
        return throwError(() => error);
      }

      if (error.status === 429) {
        toastService.error('Trop de tentatives — réessayez dans 60 secondes.');
        return throwError(() => error);
      }

      if (error.status === 400) {
        const msg = error.error?.message;
        if (msg) toastService.error(msg);
        return throwError(() => error);
      }

      if (error.status >= 500) {
        toastService.error('Une erreur serveur est survenue. Veuillez réessayer.');
        return throwError(() => error);
      }

      return throwError(() => error);
    })
  );
};
