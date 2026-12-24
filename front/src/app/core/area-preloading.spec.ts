import { TestBed } from '@angular/core/testing';
import { Route, Router } from '@angular/router';
import { of } from 'rxjs';
import { AreaPreloading } from './area-preloading';
import { AuthService } from './services/auth.service';

describe('AreaPreloading', () => {
  const page = (path: string): Route => ({ path });
  const routes: Route[] = [
    page(''), page('login'), page('garage/:slug'), page('garage/:slug/book'),
    { path: 'mon-espace', children: [page('rendez-vous')] },
    page('dashboard'), page('quotes/:id'), { path: 'settings', children: [page('garage')] },
    { path: 'admin', children: [page('dashboard')] },
  ];

  /** Écrans chargés en arrière-plan pour cette personne, à cette adresse. */
  const loaded = (role: string | null, url: string) => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [
      { provide: Router, useValue: { config: routes, url } },
      { provide: AuthService, useValue: { getCurrentUser: () => role ? { role } : null } },
    ] });
    const strategy = TestBed.inject(AreaPreloading);
    const paths: string[] = [];
    routes.flatMap(route => [route, ...(route.children ?? [])]).forEach(route =>
      strategy.preload(route, () => { paths.push(route.path!); return of(null); }));
    return paths;
  };

  it('la page d\'un garage ne charge que la réservation', () => {
    expect(loaded(null, '/garage/garage-des-tilleuls')).toEqual(['garage/:slug', 'garage/:slug/book']);
  });

  it('chacun charge son espace, pas celui des autres', () => {
    expect(loaded(null, '/')).toEqual(['login']);
    expect(loaded('CLIENT', '/mon-espace')).toEqual(['garage/:slug', 'garage/:slug/book', 'mon-espace', 'rendez-vous']);
    expect(loaded('MECHANIC', '/dashboard')).toEqual(['dashboard', 'quotes/:id', 'settings', 'garage']);
    expect(loaded('ADMIN', '/admin')).toEqual(['admin', 'dashboard']);
  });
});
