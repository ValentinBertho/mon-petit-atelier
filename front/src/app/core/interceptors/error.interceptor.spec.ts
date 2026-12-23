import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';

import { errorInterceptor } from './error.interceptor';
import { ToastService } from '../../shared/components/toast/toast.service';
import { environment } from '../../../environments/environment';

describe('errorInterceptor — renouvellement de la session', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let router: jasmine.SpyObj<Router>;
  let toast: jasmine.SpyObj<ToastService>;

  const api = environment.apiUrl;
  const refreshUrl = `${api}/auth/refresh`;
  const unauthorized = { status: 401, statusText: 'Unauthorized' };

  beforeEach(() => {
    localStorage.setItem('auth_user', JSON.stringify({ email: 'gerant@atelier.fr', role: 'GARAGE_OWNER' }));
    router = jasmine.createSpyObj<Router>('Router', ['navigate']);
    toast = jasmine.createSpyObj<ToastService>('ToastService', ['error', 'success']);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: router },
        { provide: ToastService, useValue: toast },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    localStorage.removeItem('auth_user');
  });

  it('renouvelle la session puis rejoue l\'appel, sans rien montrer', () => {
    let received: unknown;
    http.get(`${api}/clients`).subscribe(body => (received = body));

    backend.expectOne(`${api}/clients`).flush(null, unauthorized);
    backend.expectOne(refreshUrl).flush({});
    backend.expectOne(`${api}/clients`).flush(['client']);

    expect(received).toEqual(['client']);
    expect(toast.error).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('la réservation en ligne dit elle-même ce qui manque, pas la confirmation côté atelier', () => {
    const fail = (url: string) => {
      http.post(url, null).subscribe({ error: () => {} });
      backend.expectOne(url).flush({ message: 'Refusé' }, { status: 400, statusText: 'Bad Request' });
    };
    fail(`${api}/public/garages/garage-des-tilleuls/confirm`);
    expect(toast.error).not.toHaveBeenCalled();
    fail(`${api}/garages/g1/appointments/a1/confirm`);
    expect(toast.error).toHaveBeenCalledOnceWith('Refusé');
  });

  it('un bloc du suivi en erreur ne déclenche pas de toast, mais sa session se renouvelle', () => {
    const url = `${api}/admin/accounts/g1/score`;
    let failed = false;
    http.get(url).subscribe({ error: () => (failed = true) });
    backend.expectOne(url).flush(null, { status: 500, statusText: 'Server Error' });
    expect(failed).toBeTrue();
    expect(toast.error).not.toHaveBeenCalled();

    http.get(url).subscribe();
    backend.expectOne(url).flush(null, unauthorized);
    backend.expectOne(refreshUrl).flush({});
    backend.expectOne(url).flush({});
  });

  it('ne renouvelle qu\'une fois quand plusieurs appels échouent ensemble', () => {
    http.get(`${api}/clients`).subscribe();
    http.get(`${api}/quotes`).subscribe();

    backend.expectOne(`${api}/clients`).flush(null, unauthorized);
    backend.expectOne(`${api}/quotes`).flush(null, unauthorized);
    backend.expectOne(refreshUrl).flush({});

    backend.expectOne(`${api}/clients`).flush([]);
    backend.expectOne(`${api}/quotes`).flush([]);
  });

  it('referme la session quand le renouvellement est refusé', () => {
    http.get(`${api}/clients`).subscribe({ error: () => fail('aucune erreur ne doit remonter') });

    backend.expectOne(`${api}/clients`).flush(null, unauthorized);
    backend.expectOne(refreshUrl).flush(null, unauthorized);
    backend.expectOne(`${api}/clients`).flush(null, unauthorized);
    backend.expectOne(`${api}/auth/logout`).flush(null);

    expect(localStorage.getItem('auth_user')).toBeNull();
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });
});
