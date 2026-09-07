import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';

import { VehicleService } from './vehicle.service';
import { Vehicle } from '../models/vehicle.model';
import { environment } from '../../../environments/environment';

describe('VehicleService — liste paginée', () => {
  let service: VehicleService;
  let http: HttpTestingController;

  const garageId = 'garage-1';
  const base = `${environment.apiUrl}/garages/${garageId}/vehicles`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), VehicleService],
    });
    service = TestBed.inject(VehicleService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('demande une page et non le parc entier', () => {
    let received: Vehicle[] | undefined;
    service.getVehicles(garageId, 2, 20).subscribe(page => (received = page.content));

    const req = http.expectOne(r => r.url === base);
    expect(req.request.params.get('page')).toBe('2');
    expect(req.request.params.get('size')).toBe('20');

    req.flush({ content: [{ id: 'v1' }], totalPages: 5, totalElements: 87 });
    expect(received).toEqual([{ id: 'v1' } as Vehicle]);
  });

  it('envoie la recherche au serveur, sur tout le parc', () => {
    service.searchVehicles(garageId, ' AA-123 ').subscribe();

    const req = http.expectOne(r => r.url === `${base}/search`);
    expect(req.request.params.get('q')).toBe('AA-123');
    req.flush([]);
  });

  it('ne sollicite pas le serveur pour une recherche vide', () => {
    let received: Vehicle[] | undefined;
    service.searchVehicles(garageId, '   ').subscribe(v => (received = v));

    http.expectNone(`${base}/search`);
    expect(received).toEqual([]);
  });
});
