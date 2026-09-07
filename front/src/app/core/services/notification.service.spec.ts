import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';

import { NotificationService } from './notification.service';
import { environment } from '../../../environments/environment';

/**
 * Faux EventSource : le navigateur de test n'ouvre aucune connexion réseau. On garde la trace
 * des instances créées pour vérifier l'URL demandée et pour déclencher `open` / `error` à la main.
 */
class FakeEventSource {
  static instances: FakeEventSource[] = [];

  onerror: ((ev: unknown) => void) | null = null;
  closed = false;
  readonly listeners = new Map<string, ((ev: MessageEvent) => void)[]>();

  constructor(readonly url: string) {
    FakeEventSource.instances.push(this);
  }

  addEventListener(type: string, handler: (ev: MessageEvent) => void): void {
    const existing = this.listeners.get(type) ?? [];
    existing.push(handler);
    this.listeners.set(type, existing);
  }

  close(): void {
    this.closed = true;
  }

  emit(type: string, data: unknown): void {
    (this.listeners.get(type) ?? []).forEach(h => h(new MessageEvent(type, { data: JSON.stringify(data) })));
  }

  fail(): void {
    (this.listeners.get('error') ?? []).forEach(h => h(new MessageEvent('error')));
    this.onerror?.(new Event('error'));
  }

  static reset(): void {
    FakeEventSource.instances = [];
  }

  static get last(): FakeEventSource {
    return FakeEventSource.instances[FakeEventSource.instances.length - 1];
  }
}

describe('NotificationService — flux SSE', () => {
  let service: NotificationService;
  let http: HttpTestingController;
  let nativeEventSource: typeof EventSource;

  const tokenUrl = `${environment.apiUrl}/auth/sse-token`;
  const streamUrl = `${environment.apiUrl}/notifications/stream`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), NotificationService],
    });
    service = TestBed.inject(NotificationService);
    http = TestBed.inject(HttpTestingController);

    nativeEventSource = window.EventSource;
    (window as any).EventSource = FakeEventSource;
    FakeEventSource.reset();
    jasmine.clock().install();
  });

  afterEach(() => {
    jasmine.clock().uninstall();
    (window as any).EventSource = nativeEventSource;
    service.disconnectSse();
    http.verify();
  });

  /** Régression : le front envoyait `?token=<JWT>`, le filtre serveur ne lit que `?sseToken=`. */
  it('demande un jeton éphémère puis ouvre le flux avec ?sseToken=', () => {
    service.connectSse();

    const req = http.expectOne(tokenUrl);
    expect(req.request.method).toBe('POST');
    req.flush({ sseToken: 'jeton-ephemere-1', expiresIn: 30 });

    expect(FakeEventSource.instances.length).toBe(1);
    expect(FakeEventSource.last.url).toBe(`${streamUrl}?sseToken=jeton-ephemere-1`);
    expect(FakeEventSource.last.url).not.toContain('?token=');
  });

  it('relaie les notifications reçues sur le flux', () => {
    const recues: unknown[] = [];
    service.sseNotification$.subscribe(n => recues.push(n));

    service.connectSse();
    http.expectOne(tokenUrl).flush({ sseToken: 'jeton-ephemere-1', expiresIn: 30 });
    FakeEventSource.last.emit('notification', { id: '42', title: 'Nouveau devis' });

    expect(recues).toEqual([{ id: '42', title: 'Nouveau devis' } as any]);
  });

  /**
   * Le jeton est à usage unique et vaut 30 s : la reconnexion automatique du navigateur rejouerait
   * un jeton déjà consommé et boucherait en 401. Le service doit fermer le flux et en redemander un.
   */
  it('redemande un jeton neuf à chaque reconnexion', () => {
    service.connectSse();
    http.expectOne(tokenUrl).flush({ sseToken: 'jeton-ephemere-1', expiresIn: 30 });

    const premier = FakeEventSource.last;
    premier.fail();

    expect(premier.closed).withContext('le flux mort doit être fermé').toBe(true);

    jasmine.clock().tick(1_000);
    http.expectOne(tokenUrl).flush({ sseToken: 'jeton-ephemere-2', expiresIn: 30 });

    expect(FakeEventSource.instances.length).toBe(2);
    expect(FakeEventSource.last.url).toBe(`${streamUrl}?sseToken=jeton-ephemere-2`);
  });

  /** Pas de martèlement : les tentatives s'espacent et le service abandonne. */
  it('abandonne après un nombre borné de tentatives quand le jeton est refusé', () => {
    service.connectSse();

    let tentatives = 0;
    for (let i = 0; i < 20; i++) {
      const pending = http.match(tokenUrl);
      if (pending.length === 0) break;
      tentatives += pending.length;
      pending.forEach(r => r.flush('Unauthorized', { status: 401, statusText: 'Unauthorized' }));
      jasmine.clock().tick(60_000);
    }

    expect(tentatives).toBeGreaterThan(1);
    expect(tentatives).toBeLessThanOrEqual(6);
    expect(FakeEventSource.instances.length).withContext('aucun flux ouvert sans jeton').toBe(0);
    http.expectNone(tokenUrl);
  });

  it('n’ouvre plus rien après disconnectSse()', () => {
    service.connectSse();
    http.expectOne(tokenUrl).flush({ sseToken: 'jeton-ephemere-1', expiresIn: 30 });
    const flux = FakeEventSource.last;

    service.disconnectSse();

    expect(flux.closed).toBe(true);

    flux.fail();
    jasmine.clock().tick(120_000);
    http.expectNone(tokenUrl);
    expect(FakeEventSource.instances.length).toBe(1);
  });
});
