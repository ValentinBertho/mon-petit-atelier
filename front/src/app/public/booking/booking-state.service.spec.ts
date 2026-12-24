import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/services/auth.service';
import { BookingStateService } from './booking-state.service';

describe('réservation gardée sur l\'appareil', () => {
  let isClient = false;

  /** Une page rechargée : le service repart de zéro, l'appareil se souvient. */
  const reload = () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [{ provide: AuthService, useValue: { isClient: () => isClient } }] });
    return TestBed.inject(BookingStateService);
  };

  const slot = { startTime: '2026-12-24T09:00:00', endTime: '2026-12-24T09:45:00' };
  const contact = { firstName: 'Julie', lastName: 'Robin', email: 'julie@example.com', phone: '06 00 00 00 01' };

  beforeEach(() => {
    isClient = false;
    localStorage.clear();
    jasmine.clock().install().mockDate(new Date('2026-12-23T10:00:00Z'));
  });

  afterEach(() => {
    jasmine.clock().uninstall();
    localStorage.clear();
  });

  it('reprend à l\'étape atteinte, garage par garage', () => {
    let booking = reload();
    booking.open('garage-des-tilleuls');
    expect(booking.resumeStep).toBeNull();
    booking.update({ serviceId: 's1', serviceName: 'Vidange' });
    expect(reload().resumeStep).toBeNull();

    booking = reload();
    booking.open('garage-des-tilleuls');
    expect(booking.resumeStep).toBe('slot');
    booking.update({ selectedDate: '2026-12-24', selectedSlot: slot });
    expect(booking.resumeStep).toBe('vehicle');
    expect(booking.summary).toBe('Vidange, jeudi 24 décembre à 09:00');
    booking.update({ registrationNumber: 'AB-123-CD', ...contact });
    expect(booking.resumeStep).toBe('client');
    isClient = true;
    expect(booking.resumeStep).toBe('vehicle');
    booking.hold({ sessionToken: 'jeton', email: 'j***@example.com', expiresInSeconds: 600 });

    booking = reload();
    booking.open('atelier-rayon-vert');
    expect(booking.resumeStep).toBeNull();
    booking.open('garage-des-tilleuls');
    expect(booking.resumeStep).toBe('otp');
    expect(booking.state.firstName).toBe('Julie');
  });

  it('oublie tout au bout d\'une heure', () => {
    reload().open('garage-des-tilleuls');
    const booking = TestBed.inject(BookingStateService);
    booking.update({ serviceId: 's1', ...contact });
    jasmine.clock().tick(59 * 60 * 1000);
    reload().purge();
    expect(localStorage.length).toBe(1);
    jasmine.clock().tick(60 * 1000);
    reload().purge();
    expect(localStorage.length).toBe(0);
  });

  it('ne garde pas les coordonnées une fois le rendez-vous pris', () => {
    const booking = reload();
    booking.open('garage-des-tilleuls');
    booking.update({ serviceId: 's1', selectedSlot: slot, ...contact, confirmed: true });
    expect(booking.state.email).toBe('julie@example.com');
    const saved = localStorage.getItem('mpa-booking:garage-des-tilleuls')!;
    expect(saved).not.toContain('julie');
    expect(saved).not.toContain('Robin');
    expect(saved).toContain('"confirmed":true');
    expect(booking.resumeStep).toBeNull();
  });
});
