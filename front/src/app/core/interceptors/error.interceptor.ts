import { inject } from '@angular/core';
import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, throwError, EMPTY, of, switchMap } from 'rxjs';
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
  '/public/client-access',
  // Jeton SSE : l'échec est déjà géré par le service (repli sur le polling), pas de toast.
  '/auth/sse-token',
];

/** Réservation en ligne : chaque étape dit elle-même quoi faire (corriger, nouveau code, autre créneau). */
const PUBLIC_BOOKING = /\/public\/garages\/[^/]+\/(hold|confirm|resend-otp|booking-status|booking-release)$/;

/**
 * Cockpit et suivi des ateliers : chaque bloc dit lui-même « Bloc indisponible » et chaque action
 * affiche son propre message. La session y est renouvelée comme ailleurs, mais sans toast en plus.
 */
const SELF_REPORTING_PATTERNS = [
  '/admin/cockpit/',
  '/admin/accounts/',
  '/admin/feedback',
  '/admin/tags',
  '/admin/email-templates',
  '/admin/growth/',
  // Avis (NPS) : la carte affiche ses propres messages, et une question qui ne charge pas ne dit rien.
  '/nps',
];

function reportsItself(url: string): boolean {
  return SELF_REPORTING_PATTERNS.some(p => url.includes(p));
}

function isSilent(url: string): boolean {
  return SILENT_PATTERNS.some(p => url.includes(p)) || PUBLIC_BOOKING.test(url);
}

/** Appels qui portent eux-mêmes la session : on ne tente pas de les renouveler, l'appelant décide. */
function isSessionCall(url: string): boolean {
  return url.includes('/auth/refresh') || url.includes('/auth/logout');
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
        const closeSession = () => {
          authService.logout();
          toastService.error('Session expirée — veuillez vous reconnecter.');
          router.navigate(['/login']);
          return EMPTY;
        };
        if (isSessionCall(req.url)) {
          return throwError(() => error);
        }
        if (!authService.isLoggedIn()) {
          return closeSession();
        }
        // Le cookie d'accès a expiré (une heure) : on renouvelle la session puis on rejoue l'appel,
        // sans que l'utilisateur ne s'en aperçoive. L'appel est rejoué même si le renouvellement
        // échoue : un autre onglet a pu renouveler entre-temps, et le cookie est alors déjà bon.
        return authService.refreshSession().pipe(
          catchError(() => of(undefined)),
          switchMap(() => next(req)),
          catchError((retryError: HttpErrorResponse) =>
            retryError.status === 401 ? closeSession() : throwError(() => retryError))
        );
      }

      if (reportsItself(req.url)) {
        return throwError(() => error);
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
