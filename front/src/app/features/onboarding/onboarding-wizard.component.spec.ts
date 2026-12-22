import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { AvailabilityService } from '../../core/services/availability.service';
import { GarageService } from '../../core/services/garage.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { OnboardingWizardComponent } from './onboarding-wizard.component';

describe('OnboardingWizardComponent, démarrage en trois champs', () => {
  let garages: jasmine.SpyObj<GarageService>;
  let hours: jasmine.SpyObj<AvailabilityService>;
  let toast: jasmine.SpyObj<ToastService>;

  beforeEach(() => {
    garages = jasmine.createSpyObj('GarageService', ['getGarage', 'getCatalogItems', 'updateGarage', 'addService', 'addCatalogItem', 'completeOnboarding']);
    hours = jasmine.createSpyObj('AvailabilityService', ['getAvailabilities', 'createAvailability', 'deleteAvailability']);
    toast = jasmine.createSpyObj('ToastService', ['success', 'error']);
    garages.getGarage.and.returnValue(of({ id: 'g1', name: 'Garage Test', garageType: 'AUTO', onboardingCompleted: false } as any));
    garages.getCatalogItems.and.returnValue(of([]));
    garages.updateGarage.and.callFake((_id: string, g: any) => of(g));
    garages.addService.and.returnValue(of({} as any));
    garages.addCatalogItem.and.returnValue(of({} as any));
    hours.getAvailabilities.and.returnValue(of([]));
    hours.createAvailability.and.callFake((_id: string, a: any) => of({ ...a, id: a.dayOfWeek + a.startTime }));
    TestBed.configureTestingModule({
      imports: [OnboardingWizardComponent],
      providers: [
        provideRouter([]),
        { provide: GarageService, useValue: garages },
        { provide: AvailabilityService, useValue: hours },
        { provide: ToastService, useValue: toast },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', updateGarageType: () => undefined } }
      ]
    });
  });

  const start = () => {
    const fixture = TestBed.createComponent(OnboardingWizardComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  it('prépare prestations, main d\'œuvre et horaires, sans exiger le SIRET', () => {
    const wizard = start();
    wizard.quickStart();
    expect(garages.addService).toHaveBeenCalledTimes(4);
    expect(garages.addCatalogItem).toHaveBeenCalledTimes(1);
    const days = hours.createAvailability.calls.allArgs().map(([, a]) => a.dayOfWeek);
    expect([...new Set(days)]).toEqual(['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY']);
    expect(days.length).toBe(10);
    expect(wizard.step).toBe(5);
  });

  it('ne recrée rien quand on réessaie après un échec', () => {
    const wizard = start();
    garages.addService.and.returnValues(of({} as any), throwError(() => new Error()), of({} as any), of({} as any));
    wizard.quickStart();
    expect(wizard.step).toBe(1);
    expect(hours.createAvailability).not.toHaveBeenCalled();

    garages.addService.calls.reset();
    garages.addService.and.returnValue(of({} as any));
    wizard.quickStart();
    expect(garages.addService).toHaveBeenCalledTimes(1);
    expect(garages.addCatalogItem).toHaveBeenCalledTimes(1);
    expect(wizard.step).toBe(5);
  });

  it('garde les horaires déjà saisis et passe au vélo dès le choix du type', () => {
    hours.getAvailabilities.and.returnValue(of([{ id: 'a1', dayOfWeek: 'SATURDAY', startTime: '09:00:00', endTime: '12:00:00' } as any]));
    const wizard = start();
    wizard.garageInfo.garageType = 'CYCLE';
    wizard.onGarageTypeChange();
    wizard.quickStart();
    expect(hours.createAvailability).not.toHaveBeenCalled();
    expect(garages.addService.calls.allArgs().map(([, s]) => s.name)).toContain('Révision vélo');
  });

  it('dit que le SIRET est déjà pris', () => {
    const wizard = start();
    wizard.garageInfo.siret = '12345678900012';
    garages.updateGarage.and.returnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    wizard.quickStart();
    expect(toast.error.calls.mostRecent().args[0]).toContain('SIRET');
  });
});
