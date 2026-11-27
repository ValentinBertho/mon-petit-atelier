import { ApplicationConfig, LOCALE_ID, isDevMode, ErrorHandler } from '@angular/core';
import { PreloadAllModules, provideRouter, Router, withPreloading } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideServiceWorker } from '@angular/service-worker';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import * as Sentry from '@sentry/angular';
import { environment } from '../environments/environment';
import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { errorInterceptor } from './core/interceptors/error.interceptor';

registerLocaleData(localeFr);

// N'initialiser Sentry que si un DSN réel est fourni. Sans ce garde, un DSN vide ou resté au
// placeholder faisait échouer l'init et laissait croire que le monitoring front était actif.
const sentryEnabled = !!environment.sentryDsn && !environment.sentryDsn.startsWith('REMPLACE_PAR');

if (sentryEnabled) {
  Sentry.init({
    dsn: environment.sentryDsn,
    environment: environment.production ? 'production' : 'development',
    tracesSampleRate: 0.2,
    integrations: [
      Sentry.browserTracingIntegration(),
    ],
  });
} else if (environment.production) {
  console.warn('[Sentry] Aucun DSN configuré : les erreurs front ne seront pas remontées.');
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes, withPreloading(PreloadAllModules)),
    provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
    provideAnimations(),
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    ...(sentryEnabled ? [
      { provide: ErrorHandler, useValue: Sentry.createErrorHandler() },
      { provide: Sentry.TraceService, deps: [Router] },
    ] : []),
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000'
    })
  ]
};
