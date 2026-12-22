import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import { ClientMatch } from '../../../core/models/counter-intake.model';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { CounterIntakeComponent } from './counter-intake.component';

const julie: ClientMatch = {
  clientId: 'c1', firstName: 'Julie', lastName: 'Robin', phone: '06 12 34 56 78',
  vehicles: [{ id: 'v1', label: 'Peugeot 208 - AB-123-CD', bike: false }],
  matchedVehicleId: null, reason: null,
  appointment: { id: 'a1', startTime: '2026-12-22T14:00:00', serviceName: 'Vidange', vehicleId: 'v1' },
};

describe('CounterIntakeComponent', () => {
  let fixture: ComponentFixture<CounterIntakeComponent>;
  let component: CounterIntakeComponent;
  let clients: jasmine.SpyObj<ClientService>;
  let router: jasmine.SpyObj<Router>;

  beforeEach(() => {
    clients = jasmine.createSpyObj('ClientService', ['lookupClients', 'findKnownClients', 'openCounterIntake']);
    clients.lookupClients.and.returnValue(of([julie]));
    clients.findKnownClients.and.returnValue(of([]));
    clients.openCounterIntake.and.returnValue(of({ documentType: 'REPAIR_ORDER', documentId: 'or1', alreadyOpen: false }));
    router = jasmine.createSpyObj('Router', ['navigate']);
    TestBed.configureTestingModule({
      imports: [CounterIntakeComponent],
      providers: [
        { provide: ClientService, useValue: clients },
        { provide: Router, useValue: router },
        { provide: ToastService, useValue: jasmine.createSpyObj('ToastService', ['success', 'error']) },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', isBikeWorkshop: () => false, getCurrentUser: () => ({ garageType: 'AUTO' }) } },
      ],
    });
    fixture = TestBed.createComponent(CounterIntakeComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('crée le client et commence la réparation avec quatre champs', () => {
    Object.assign(component, { name: 'Marc Petit', phone: '0611223344', vehicleText: 'EF-456-GH Renault Clio', demand: 'Bruit au freinage' });
    component.submit('REPAIR_ORDER');
    expect(clients.openCounterIntake).toHaveBeenCalledOnceWith('g1', jasmine.objectContaining({
      target: 'REPAIR_ORDER', firstName: 'Marc', lastName: 'Petit', phone: '0611223344', demand: 'Bruit au freinage',
      newClientConfirmed: false,
      newVehicle: { registrationNumber: 'EF-456-GH', brand: 'Renault', model: 'Clio', vehicleType: 'AUTO' },
    }));
    expect(router.navigate).toHaveBeenCalledWith(['/repair-orders', 'or1']);
  });

  it('dit ce qui manque, sans appeler l\'API', () => {
    component.name = 'Petit';
    component.submit('REPAIR_ORDER');
    expect(component.nameError).toContain('prénom');
    expect(component.vehicleError).toContain('véhicule');
    expect(clients.findKnownClients).not.toHaveBeenCalled();
  });

  it('un devis se passe de véhicule', () => {
    component.name = 'Marc Petit';
    component.submit('QUOTE');
    expect(clients.openCounterIntake).toHaveBeenCalled();
  });

  it('propose le client connu et reprend son véhicule et son rendez-vous du jour', fakeAsync(() => {
    component.onTyped('name', 'rob');
    tick(300);
    expect(component.suggestions).toEqual([julie]);
    component.select(julie);
    expect(component.vehicleId).toBe('v1');
    expect(component.demand).toBe('Vidange');
    component.submit('REPAIR_ORDER');
    expect(clients.openCounterIntake).toHaveBeenCalledOnceWith('g1', jasmine.objectContaining({
      clientId: 'c1', vehicleId: 'v1', appointmentId: 'a1',
    }));
  }));

  it('garde le véhicule saisi, et laisse alors le rendez-vous d\'un autre véhicule', () => {
    component.vehicleText = 'EF-456-GH Renault Clio';
    component.select(julie);
    expect(component.vehicleId).toBeNull();
    expect(component.appointment).toBeNull();
  });

  it('attend un choix quand la fiche existe déjà', () => {
    clients.findKnownClients.and.returnValue(of([{ ...julie, reason: 'PHONE' }]));
    Object.assign(component, { name: 'Julie Durand', phone: '0612345678' });
    component.submit('QUOTE');
    expect(clients.openCounterIntake).not.toHaveBeenCalled();
    component.knownClients.createAnyway();
    expect(clients.openCounterIntake).toHaveBeenCalledOnceWith('g1', jasmine.objectContaining({ newClientConfirmed: true }));
  });

  it('garde la saisie après un refus', () => {
    clients.openCounterIntake.and.returnValue(throwError(() => ({ error: { message: 'Refusé' } })));
    component.name = 'Marc Petit';
    component.submit('QUOTE');
    expect(component.error).toBe('Refusé');
    expect(component.saving).toBeNull();
    expect(component.name).toBe('Marc Petit');
  });
});
