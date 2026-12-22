import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Garage, WorkshopCatalogItem } from '../../../core/models/garage.model';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { ModuleService } from '../../../core/services/module.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { PriceListComponent } from './price-list.component';

const diagnostic = {
  id: 's1', name: 'Diagnostic', lineType: 'OTHER', priceTtc: 65, defaultPriceHt: 54.17, tvaRate: 20,
  active: true, bookable: true, durationMinutes: 30, category: 'DIAGNOSTICS', createdAt: ''
} as WorkshopCatalogItem;

registerLocaleData(localeFr);

describe('PriceListComponent', () => {
  let garageService: jasmine.SpyObj<GarageService>;
  let toast: jasmine.SpyObj<ToastService>;
  let component: PriceListComponent;

  beforeEach(() => {
    garageService = jasmine.createSpyObj('GarageService', ['getCatalogItems', 'addCatalogItem', 'updateCatalogItem', 'deleteCatalogItem']);
    toast = jasmine.createSpyObj('ToastService', ['success', 'error']);
    garageService.getCatalogItems.and.returnValue(of([diagnostic]));
    garageService.addCatalogItem.and.returnValue(of(diagnostic));
    garageService.updateCatalogItem.and.returnValue(of(diagnostic));
    TestBed.configureTestingModule({
      imports: [PriceListComponent],
      providers: [
        { provide: GarageService, useValue: garageService },
        { provide: ToastService, useValue: toast },
        { provide: ConfirmDialogService, useValue: { confirm: () => Promise.resolve(true) } },
        { provide: AuthService, useValue: { getGarageId: () => 'g1' } },
        { provide: ModuleService, useValue: { hasBooking: true, hasCommercial: true } },
      ]
    });
    const fixture = TestBed.createComponent(PriceListComponent);
    component = fixture.componentInstance;
    component.garage = { defaultTvaRate: 20, allowedTvaRates: [20, 10, 0], garageType: 'AUTO' } as Garage;
    fixture.detectChanges();
  });

  it('envoie le prix saisi et montre l\'autre', () => {
    component.add();
    component.form.patchValue({ name: 'Vidange', priceTtc: 89 });
    component.onTtcTyped();
    expect(component.form.value.priceHt).toBe(74.17);
    component.save();
    const sent = garageService.addCatalogItem.calls.mostRecent().args[1];
    expect(sent.priceTtc).toBe(89);
    expect(sent.defaultPriceHt).toBeUndefined();
    expect(sent.bookable).toBeTrue();
    expect(sent.durationMinutes).toBe(60);
  });

  it('ne propose pas une pièce en rendez-vous et exige son prix', () => {
    component.add();
    component.chooseType('PART');
    component.form.patchValue({ name: 'Filtre' });
    component.save();
    expect(toast.error).toHaveBeenCalledWith('Indiquez le prix.');
    component.form.patchValue({ priceHt: 8.9 });
    component.onHtTyped();
    component.save();
    const sent = garageService.addCatalogItem.calls.mostRecent().args[1];
    expect(sent.defaultPriceHt).toBe(8.9);
    expect(sent.bookable).toBeFalse();
  });

  it('désactive une prestation sans changer son prix ni sa durée', () => {
    component.toggleActive(diagnostic);
    const sent = garageService.updateCatalogItem.calls.mostRecent().args[2];
    expect(sent).toEqual(jasmine.objectContaining({ active: false, priceTtc: 65, bookable: true, durationMinutes: 30, category: 'DIAGNOSTICS' }));
  });
});
