import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AppointmentService } from '../../../core/services/appointment.service';
import { AuthService } from '../../../core/services/auth.service';
import { ClosureDayService } from '../../../core/services/closure-day.service';
import { ClientService } from '../../../core/services/client.service';
import { GarageService } from '../../../core/services/garage.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { AppointmentNewComponent } from './appointment-new.component';

describe('AppointmentNewComponent', () => {
  let fixture: ComponentFixture<AppointmentNewComponent>;
  let component: AppointmentNewComponent;
  let clients: jasmine.SpyObj<ClientService>;
  let appointments: jasmine.SpyObj<AppointmentService>;
  let vehicles: jasmine.SpyObj<VehicleService>;

  beforeEach(() => {
    clients = jasmine.createSpyObj('ClientService', ['getClients', 'createClient', 'findKnownClients']);
    clients.getClients.and.returnValue(of({ content: [] } as any));
    clients.createClient.and.returnValue(of({ id: 'c1', firstName: 'Marc', lastName: 'Petit' } as any));
    clients.findKnownClients.and.returnValue(of([]));
    vehicles = jasmine.createSpyObj('VehicleService', ['getByClient', 'createVehicle']);
    vehicles.getByClient.and.returnValue(of([{ id: 'v1' }] as any));
    vehicles.createVehicle.and.returnValue(of({ id: 'v1' } as any));
    appointments = jasmine.createSpyObj('AppointmentService', ['getAvailableSlots', 'getAppointments', 'createAppointment', 'confirmAppointment']);
    appointments.getAvailableSlots.and.returnValue(of([]));
    appointments.getAppointments.and.returnValue(of([]));
    TestBed.configureTestingModule({
      imports: [AppointmentNewComponent],
      providers: [
        provideRouter([]),
        { provide: ClientService, useValue: clients },
        { provide: VehicleService, useValue: vehicles },
        { provide: AppointmentService, useValue: appointments },
        { provide: GarageService, useValue: { getServices: () => of([]) } },
        { provide: ClosureDayService, useValue: {
          getHolidays: () => of([{ key: 'CHRISTMAS', label: 'Noël', nextDate: '2026-12-25', open: false }, { key: 'NEW_YEAR', label: 'Jour de l\'An', nextDate: '2027-01-01', open: true }]),
          getClosureDays: () => of([{ id: 'f1', closureDate: '2026-12-28', reason: 'Congés' }]),
        } },
        { provide: MechanicService, useValue: { getMechanics: () => of([]) } },
        { provide: ToastService, useValue: jasmine.createSpyObj('ToastService', ['success', 'error']) },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', isBikeWorkshop: () => false, getCurrentUser: () => ({}) } },
      ],
    });
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture = TestBed.createComponent(AppointmentNewComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('dit ce qui manque au lieu de bloquer le bouton', () => {
    component.onSubmit(true);
    expect(component.error).toBe('Il manque : le client, la prestation, le créneau.');
  });

  it('ne crée pas une seconde fiche quand on recommence après un refus', () => {
    appointments.createAppointment.and.returnValue(throwError(() => ({ error: { message: 'Créneau pris' } })));
    component.setClientMode('new');
    component.newClientForm.patchValue({ firstName: 'Marc', lastName: 'Petit' });
    component.setVehicleMode('new');
    component.newVehicleForm.patchValue({ registrationNumber: 'EF-456-GH' });
    component.form.patchValue({ serviceId: 's1', startTime: '2026-12-23T09:00:00' });
    component.onSubmit(true);

    expect(component.error).toBe('Créneau pris');
    expect(component.form.value.startTime).toBe('');
    expect(appointments.getAvailableSlots).toHaveBeenCalled();

    component.form.patchValue({ startTime: '2026-12-23T10:00:00' });
    component.onSubmit(true);
    expect(clients.createClient).toHaveBeenCalledTimes(1);
    expect(vehicles.createVehicle).toHaveBeenCalledTimes(1);
    expect(appointments.createAppointment).toHaveBeenCalledTimes(2);
    expect(appointments.createAppointment.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining({ clientId: 'c1', vehicleId: 'v1' }));
  });

  it('dit pourquoi un jour fermé n\'a aucun créneau', () => {
    const reasonOn = (date: string) => { component.selectedDate = date; return component.closedReason; };
    expect(reasonOn('2026-12-25')).toBe('Noël');
    expect(reasonOn('2026-12-28')).toBe('Congés');
    expect(reasonOn('2027-01-01')).toBeNull();
  });

  it('choisit le seul véhicule du client', () => {
    component.onClientSelect('c1');
    expect(component.form.value.vehicleId).toBe('v1');
  });
});
