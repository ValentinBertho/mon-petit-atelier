import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ClientImportPreview } from '../../../core/models/client-import.model';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { ClientImportComponent } from './client-import.component';

describe('ClientImportComponent', () => {
  let fixture: ComponentFixture<ClientImportComponent>;
  let service: jasmine.SpyObj<ClientService>;

  const file = new File(['x'], 'clients.csv');
  const preview = (over: Partial<ClientImportPreview> = {}): ClientImportPreview => ({
    sheetName: null, rowCount: 2, ready: true, newClients: 2, newVehicles: 1, knownClients: 0, knownVehicles: 0, motReminders: 0,
    columns: [{ index: 0, title: 'Nom', example: 'Durand', field: 'LAST_NAME' }, { index: 1, title: 'Ref', example: '12', field: null }],
    examples: [], skippedRows: 0, warnings: 0, notices: [], ...over
  });

  beforeEach(() => {
    service = jasmine.createSpyObj('ClientService', ['getImports', 'previewImport', 'runImport', 'cancelImport']);
    service.getImports.and.returnValue(of([]));
    service.previewImport.and.returnValue(of(preview()));
    service.runImport.and.returnValue(of({ id: 'i1', createdAt: '2026-12-22T10:00:00', clientsCreated: 2, vehiclesCreated: 1, cancelledAt: null }));
    TestBed.configureTestingModule({
      imports: [ClientImportComponent],
      providers: [
        provideRouter([]),
        { provide: ClientService, useValue: service },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', isBikeWorkshop: () => false, getCurrentUser: () => ({ garageType: 'AUTO' }) } },
        { provide: ToastService, useValue: jasmine.createSpyObj('ToastService', ['success', 'error']) },
        { provide: ConfirmDialogService, useValue: { confirm: () => Promise.resolve(true) } }
      ]
    });
    fixture = TestBed.createComponent(ClientImportComponent);
    fixture.detectChanges();
  });

  const button = () => fixture.nativeElement.querySelector('.ci-footer button') as HTMLButtonElement;

  it('n\'enregistre rien avant le dernier bouton, puis envoie les colonnes relues', () => {
    fixture.componentInstance.open(file);
    fixture.detectChanges();
    expect(service.runImport).not.toHaveBeenCalled();
    expect(button().textContent).toContain('Importer 2 clients et 1 véhicule');

    button().click();
    expect(service.runImport).toHaveBeenCalledOnceWith('g1', file, 'LAST_NAME,');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.ci-done').textContent).toContain('2 clients et 1 véhicule');
  });

  it('bloque l\'import tant que la colonne du nom est inconnue, et relit après un changement', () => {
    service.previewImport.and.returnValue(of(preview({ ready: false })));
    fixture.componentInstance.open(file);
    fixture.detectChanges();
    expect(button().disabled).toBeTrue();

    fixture.componentInstance.preview!.columns[1].field = 'PHONE';
    fixture.componentInstance.onColumnChange();
    expect(service.previewImport).toHaveBeenCalledWith('g1', file, 'LAST_NAME,PHONE');
  });

  it('affiche la raison donnée par le serveur quand le fichier est illisible', () => {
    service.previewImport.and.returnValue(throwError(() => new HttpErrorResponse({ status: 400, error: { message: 'Enregistrez-le en .xlsx.' } })));
    fixture.componentInstance.open(file);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.ci-error').textContent).toContain('Enregistrez-le en .xlsx.');
  });
});
