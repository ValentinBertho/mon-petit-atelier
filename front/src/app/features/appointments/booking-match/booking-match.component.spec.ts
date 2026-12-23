import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { BookingMatch } from '../../../core/models/appointment.model';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { BookingMatchComponent } from './booking-match.component';

describe('BookingMatchComponent', () => {
  let fixture: ComponentFixture<BookingMatchComponent>;
  let api: jasmine.SpyObj<AppointmentService>;
  let confirm: jasmine.Spy;

  const match: BookingMatch = {
    reason: 'VEHICLE', clientId: 'c-marc', clientName: 'Marc Petit', clientPhone: '06 00 00 00 02', clientEmail: null,
    vehicleLabel: 'Peugeot 208 - AB-123-CD', declaredVehicle: null, samePhone: false, mergeable: true
  };

  const open = (found: BookingMatch | null, owner = true) => {
    api = jasmine.createSpyObj('AppointmentService', ['getBookingMatch', 'mergeBookingMatch', 'transferMatchedVehicle']);
    api.getBookingMatch.and.returnValue(of(found));
    api.mergeBookingMatch.and.returnValue(of(undefined));
    confirm = jasmine.createSpy('confirm').and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [BookingMatchComponent],
      providers: [
        provideRouter([]),
        { provide: AppointmentService, useValue: api },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', isGarageOwner: () => owner } },
        { provide: ConfirmDialogService, useValue: { confirm } },
        { provide: ToastService, useValue: jasmine.createSpyObj('ToastService', ['success', 'error']) },
      ],
    });
    fixture = TestBed.createComponent(BookingMatchComponent);
    fixture.componentRef.setInput('appointment', { id: 'rdv1', clientFullName: 'Julie Robin' });
    fixture.detectChanges();
  };
  const buttons = () => [...fixture.nativeElement.querySelectorAll('button')].map((b: HTMLElement) => b.textContent!.trim());

  it('ne montre rien quand le garage ne connaît pas la personne', () => {
    open(null);
    expect(fixture.nativeElement.textContent.trim()).toBe('');
  });

  it('prévient de ce que la personne verra avant de réunir les fiches', async () => {
    open(match);
    const settled = jasmine.createSpy('settled');
    fixture.componentInstance.settled.subscribe(settled);
    expect(buttons()).toEqual(['C\'est la même personne', 'Le véhicule a changé de propriétaire']);

    confirm.and.resolveTo(false);
    await fixture.componentInstance.merge(match);
    expect(api.mergeBookingMatch).not.toHaveBeenCalled();

    confirm.and.resolveTo(true);
    await fixture.componentInstance.merge(match);
    expect(confirm.calls.mostRecent().args[0].message).toContain('les devis et les factures de la fiche de Marc Petit');
    expect(confirm.calls.mostRecent().args[0].message).toContain('06 00 00 00 02');
    expect(api.mergeBookingMatch).toHaveBeenCalledWith('g1', 'rdv1', 'c-marc');
    expect(settled).toHaveBeenCalled();
  });

  it('deux fiches facturées restent séparées, et le mécanicien ne décide pas', () => {
    open({ ...match, reason: 'PHONE', mergeable: false });
    expect(buttons()).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('elles restent séparées');
    TestBed.resetTestingModule();
    open(match, false);
    expect(buttons()).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('Marc Petit');
  });
});
