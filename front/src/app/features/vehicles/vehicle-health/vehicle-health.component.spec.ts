import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { VehicleHealthComponent } from './vehicle-health.component';
import { VehicleService } from '../../../core/services/vehicle.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { VehicleHealth } from '../../../core/models/vehicle.model';

describe('VehicleHealthComponent', () => {
  const health = (): VehicleHealth => ({
    openFindings: [{
      itemId: 'i1', category: 'BRAKES', label: 'Plaquettes avant', status: 'ORANGE', notes: '60 %',
      photoUrl: null, since: '2026-03-12', lastSeen: '2026-03-12', repairOrderId: 'ro1', repairOrderNumber: 'OR-1',
    }],
    mileageHistory: [1, 2, 3, 4, 5, 6, 7].map(i => ({
      date: `2026-0${i}-01`, mileage: 10000 * i, source: 'ENTRY' as const, repairOrderId: null, reference: null,
      lowerThanPrevious: false,
    })),
    estimatedAnnualMileage: 120000,
  });

  let vehicles: jasmine.SpyObj<VehicleService>;
  let component: VehicleHealthComponent;

  beforeEach(() => {
    vehicles = jasmine.createSpyObj<VehicleService>('VehicleService', ['getVehicleHealth', 'resolveHealthFinding']);
    vehicles.getVehicleHealth.and.returnValue(of(health()));
    vehicles.resolveHealthFinding.and.returnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [VehicleHealthComponent],
      providers: [
        provideRouter([]),
        { provide: VehicleService, useValue: vehicles },
        { provide: ConfirmDialogService, useValue: { confirm: () => Promise.resolve(true) } },
      ],
    });
    const fixture = TestBed.createComponent(VehicleHealthComponent);
    component = fixture.componentInstance;
    component.garageId = 'g1';
    component.vehicleId = 'v1';
    fixture.detectChanges();
  });

  it('affiche les cinq relevés les plus récents en premier', () => {
    expect(component.mileageRows.length).toBe(5);
    expect(component.mileageRows[0].mileage).toBe(70000);
    component.showAllMileage = true;
    expect(component.mileageRows.length).toBe(7);
  });

  it('retire le point marqué traité', async () => {
    await component.resolve(component.health!.openFindings[0]);

    expect(vehicles.resolveHealthFinding).toHaveBeenCalledWith('g1', 'v1', 'i1');
    expect(component.health!.openFindings.length).toBe(0);
  });
});
