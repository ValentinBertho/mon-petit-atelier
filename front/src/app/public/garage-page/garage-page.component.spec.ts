import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { GaragePublic } from '../../core/models/garage.model';
import { AppointmentService } from '../../core/services/appointment.service';
import { GarageService } from '../../core/services/garage.service';
import { GaragePageComponent } from './garage-page.component';

describe('GaragePageComponent', () => {
  const garage = {
    name: 'Garage des Tilleuls', slug: 'garage-des-tilleuls', garageType: 'AUTO', city: 'Angers', zipCode: '49000',
    addressLine1: '27 rue des Tilleuls', phone: '0261915500', bookingEnabled: true, availabilities: [], upcomingClosures: [],
    services: [
      { id: 'long', name: 'Révision', active: true, durationMinutes: 120 },
      { id: 'court', name: 'Diagnostic', active: true, durationMinutes: 30 }
    ]
  } as unknown as GaragePublic;
  let slots: jasmine.Spy;

  function open(changes: Partial<GaragePublic> = {}): ComponentFixture<GaragePageComponent> {
    TestBed.configureTestingModule({
      imports: [GaragePageComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ slug: garage.slug }) } } },
        { provide: GarageService, useValue: { getPublicGarage: () => of({ ...garage, ...changes }) } },
        { provide: AppointmentService, useValue: { getNearestPublicSlots: slots } }
      ]
    });
    const fixture = TestBed.createComponent(GaragePageComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    localStorage.clear();
    slots = jasmine.createSpy().and.returnValue(of([{ date: '2099-03-02', startTime: '2099-03-02T08:30:00' }]));
  });

  it('dessine la façade et annonce la prochaine place de la prestation la plus courte', () => {
    const page = open();
    const element: HTMLElement = page.nativeElement;
    expect(element.querySelector('app-facade')).not.toBeNull();
    expect(slots.calls.mostRecent().args[2]).toBe('court');
    expect(element.textContent).toContain('Prochaine place');
    expect(element.textContent).toMatch(/lundi 2 mars, 8\sh\s30/);
    page.destroy();
  });

  it('montre la photo de l\'atelier à la place du dessin', () => {
    const page = open({ coverPhotoUrl: 'data:image/gif;base64,R0lGODlhAQABAAAAACw=' });
    expect(page.nativeElement.querySelector('app-facade')).toBeNull();
    page.destroy();
  });

  it('photo illisible : la façade dessinée revient', () => {
    const page = open({ coverPhotoUrl: 'data:image/gif;base64,R0lGODlhAQABAAAAACw=' });
    page.nativeElement.querySelector('img.gp-front').dispatchEvent(new Event('error'));
    page.detectChanges();
    expect(page.nativeElement.querySelector('app-facade')).not.toBeNull();
    page.destroy();
  });

  it('sans réponse sur les créneaux, la page s\'affiche quand même', () => {
    slots.and.returnValue(throwError(() => new Error('panne')));
    const page = open();
    expect(page.nativeElement.textContent).toContain('Garage des Tilleuls');
    expect(page.nativeElement.textContent).not.toContain('Prochaine place');
    page.destroy();
  });
});
