import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { RepairOrderService } from './repair-order.service';
import { clearOfflineRepairOrders } from '../offline-repair-orders';
import { environment } from '../../../environments/environment';

describe('RepairOrderService sans réseau', () => {
  let service: RepairOrderService;
  let http: HttpTestingController;
  const url = `${environment.apiUrl}/garages/g1/repair-orders/or-1`;

  beforeEach(() => {
    clearOfflineRepairOrders();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(RepairOrderService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => clearOfflineRepairOrders());

  it("relit l'OR déjà ouvert dans la journée quand le réseau manque", () => {
    service.getRepairOrder('g1', 'or-1').subscribe();
    http.expectOne(url).flush({ id: 'or-1', status: 'IN_PROGRESS', orderNumber: 'OR-1' });
    expect(service.offlineCopyAt).toBeNull();

    let shown: any;
    service.getRepairOrder('g1', 'or-1').subscribe(ro => shown = ro);
    http.expectOne(url).error(new ProgressEvent('error'), { status: 0 });
    expect(shown.orderNumber).toBe('OR-1');
    expect(service.offlineCopyAt).not.toBeNull();
  });

  it('laisse passer une vraie erreur du serveur', () => {
    service.getRepairOrder('g1', 'or-1').subscribe();
    http.expectOne(url).flush({ id: 'or-1', status: 'IN_PROGRESS' });

    let failed = false;
    service.getRepairOrder('g1', 'or-1').subscribe({ error: () => failed = true });
    http.expectOne(url).flush({}, { status: 404, statusText: 'Not Found' });
    expect(failed).toBeTrue();
  });
});
