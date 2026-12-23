import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { BookingStateService } from '../booking-state.service';
import { StepOtpComponent } from './step-otp.component';

describe('StepOtpComponent', () => {
  let fixture: ComponentFixture<StepOtpComponent>;
  let component: StepOtpComponent;
  let booking: BookingStateService;
  let api: jasmine.SpyObj<AppointmentService>;
  let navigate: jasmine.Spy;

  const slot = { startTime: '2026-12-24T09:00:00', endTime: '2026-12-24T09:45:00' };
  const refused = (status: number, message?: string) => throwError(() => ({ status, error: message ? { message } : null }));
  const path = () => navigate.calls.mostRecent().args[0].join('/');
  const text = () => fixture.nativeElement.textContent.replace(/\s+/g, ' ');

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.removeItem('mpa-booking-link');
    api = jasmine.createSpyObj('AppointmentService', ['confirmPublicBooking', 'resendPublicOtp', 'getPublicBookingStatus']);
    navigate = jasmine.createSpy('navigate');
    TestBed.configureTestingModule({
      imports: [StepOtpComponent],
      providers: [
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ slug: 'garage-des-tilleuls' }) } } },
        { provide: Router, useValue: { navigate } },
        { provide: AppointmentService, useValue: api },
        { provide: AuthService, useValue: { isClient: () => false } },
        { provide: GarageService, useValue: { getPublicGarage: () => of({ name: 'Garage des Tilleuls', garageType: 'AUTO', phone: '01 99 00 12 34' }) } },
      ],
    });
    booking = TestBed.inject(BookingStateService);
    booking.open('garage-des-tilleuls');
  });

  afterEach(() => {
    fixture.destroy();
    localStorage.clear();
  });

  const open = () => {
    fixture = TestBed.createComponent(StepOtpComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  };

  const hold = () => {
    booking.update({ garageName: 'Garage des Tilleuls', serviceId: 's1', serviceName: 'Vidange', selectedDate: '2026-12-24', selectedSlot: slot, email: 'julie@example.com' });
    booking.hold({ sessionToken: 'jeton', email: 'j***@example.com', expiresInSeconds: 600 });
    open();
  };

  it('le lien de l\'e-mail remplit le code, même sur un autre appareil', () => {
    sessionStorage.setItem('mpa-booking-link', 't=jeton&c=123456');
    api.getPublicBookingStatus.and.returnValue(of({
      serviceId: 's1', serviceName: 'Vidange', startTime: slot.startTime, endTime: slot.endTime, email: 'j***@example.com', expiresInSeconds: 420
    }));
    open();
    expect(api.getPublicBookingStatus).toHaveBeenCalledWith('garage-des-tilleuls', 'jeton');
    expect(component.otpCode).toBe('123456');
    expect(text()).toContain('Garage des Tilleuls');
    expect(text()).toContain('Vidange, jeudi 24 décembre à 09:00');
    expect(sessionStorage.getItem('mpa-booking-link')).toBeNull();
  });

  it('un code faux laisse réessayer, une panne garde le code saisi', () => {
    hold();
    component.otpCode = '111111';
    api.confirmPublicBooking.and.returnValue(refused(400, 'Code incorrect. Encore 4 essais.'));
    component.submitOtp();
    fixture.detectChanges();
    expect(text()).toContain('Encore 4 essais');
    expect(component.otpCode).toBe('');

    component.otpCode = '222222';
    api.confirmPublicBooking.and.returnValue(refused(0));
    component.submitOtp();
    expect(component.otpCode).toBe('222222');
    expect(component.errorMessage).toContain('votre place est gardée');

    api.confirmPublicBooking.and.returnValue(of({ id: 'rdv1', status: 'PENDING' } as any));
    component.submitOtp();
    expect(booking.state.confirmed).toBeTrue();
    expect(path()).toBe('/garage/garage-des-tilleuls/book/confirmation');
  });

  it('un code expiré se redemande sans rien ressaisir', () => {
    hold();
    component.otpCode = '111111';
    api.confirmPublicBooking.and.returnValue(refused(410, 'Ce code a expiré.'));
    component.submitOtp();
    fixture.detectChanges();
    expect(text()).toContain('Recevoir un nouveau code');

    api.resendPublicOtp.and.returnValue(of({ sessionToken: 'jeton', email: 'j***@example.com', expiresInSeconds: 600 }));
    component.resendOtp();
    fixture.detectChanges();
    expect(component.isExpired).toBeFalse();
    expect(text()).toContain('Entrez le code reçu par e-mail');
    expect(booking.state.email).toBe('julie@example.com');
  });

  it('un créneau pris entre-temps ramène au choix de l\'heure, avec l\'explication', () => {
    hold();
    component.otpCode = '111111';
    api.confirmPublicBooking.and.returnValue(refused(409, 'Ce créneau vient d\'être pris.'));
    component.submitOtp();
    expect(path()).toBe('/garage/garage-des-tilleuls/book/slot');
    expect(navigate.calls.mostRecent().args[1]).toEqual({ state: { notice: 'Ce créneau vient d\'être pris.' } });
    expect(booking.state.email).toBe('julie@example.com');
  });
});
