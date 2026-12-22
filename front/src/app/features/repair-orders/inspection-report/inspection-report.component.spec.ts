import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { InspectionReport, InspectionReportItem } from '../../../core/models/inspection-report.model';
import { AuthService } from '../../../core/services/auth.service';
import { FileUploadService } from '../../../core/services/file-upload.service';
import { GarageService } from '../../../core/services/garage.service';
import { InspectionReportService } from '../../../core/services/inspection-report.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { InspectionReportComponent } from './inspection-report.component';

const KEY = 'mpa-inspection:u1:or1';

function item(id: string, label: string, status: InspectionReportItem['status'] = 'UNCHECKED'): InspectionReportItem {
  return { id, label, status, category: 'BRAKES', notes: '', includeInQuote: false, sortOrder: 0, catalogItems: [] };
}

function reportWith(...items: InspectionReportItem[]): InspectionReport {
  return { id: 'r1', repairOrderId: 'or1', repairOrderNumber: 'OR-1', notes: '', items, createdAt: '2026-12-22T10:00:00' };
}

describe('InspectionReportComponent', () => {
  let service: jasmine.SpyObj<InspectionReportService>;
  let uploads: Subject<string>[];
  let toast: jasmine.SpyObj<ToastService>;
  let impersonating: boolean;
  let fixture: ComponentFixture<InspectionReportComponent>;

  function open(): InspectionReportComponent {
    fixture = TestBed.createComponent(InspectionReportComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  function photo(component: InspectionReportComponent, index: number): void {
    const input = { files: [new File(['x'], 'p.jpg')], value: 'p.jpg' };
    component.takePhoto(component.items[index], { target: input } as unknown as Event);
    fixture.detectChanges();
  }

  beforeEach(() => {
    localStorage.removeItem(KEY);
    impersonating = false;
    uploads = [];
    service = jasmine.createSpyObj('InspectionReportService', ['getReport', 'saveReport', 'sendToClient', 'generateQuote', 'downloadPdf']);
    service.getReport.and.callFake(() => of(reportWith(item('a', 'Freins avant'), item('b', 'Freins arrière'))));
    service.saveReport.and.callFake((_g, _o, request) => of(reportWith(
      ...request.items.map((it, i) => ({ ...it, id: `n${i}`, catalogItems: [] })))));
    toast = jasmine.createSpyObj('ToastService', ['success', 'error']);
    TestBed.configureTestingModule({
      imports: [InspectionReportComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'or1' }) } } },
        { provide: InspectionReportService, useValue: service },
        { provide: ToastService, useValue: toast },
        { provide: ConfirmDialogService, useValue: { confirm: () => Promise.resolve(true) } },
        { provide: GarageService, useValue: { getCatalogItems: () => of([]) } },
        { provide: RepairOrderService, useValue: { getRepairOrder: () => of(null) } },
        { provide: FileUploadService, useValue: { uploadPhoto: () => { const s = new Subject<string>(); uploads.push(s); return s; } } },
        { provide: AuthService, useValue: {
          getGarageId: () => 'g1', getCurrentUser: () => ({ userId: 'u1' }), isImpersonating: () => impersonating } },
      ]
    });
  });

  afterEach(() => {
    fixture?.destroy();
    localStorage.removeItem(KEY);
  });

  it('photographie en plein écran et passe au point suivant sans attendre l\'envoi', () => {
    const component = open();
    component.startFlashcard();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.flashcard-body input[type=file]')).not.toBeNull();

    photo(component, 0);
    component.flashcardSetStatus('GREEN');
    fixture.detectChanges();
    expect(component.flashcardIndex).toBe(1);

    uploads[0].next('/api/uploads/1.jpg');
    expect(component.items[0].photoUrl).toBe('/api/uploads/1.jpg');
  });

  it('attend la photo en cours avant d\'enregistrer à la fin', () => {
    const component = open();
    component.startFlashcard();
    component.flashcardSetStatus('GREEN');
    photo(component, 1);
    component.flashcardSetStatus('GREEN');
    expect(service.saveReport).not.toHaveBeenCalled();

    uploads[0].next('/api/uploads/2.jpg');
    expect(service.saveReport.calls.mostRecent().args[2].items[1].photoUrl).toBe('/api/uploads/2.jpg');
    expect(toast.success).toHaveBeenCalledWith('Rapport enregistré.');
  });

  it('garde une photo refusée pour la renvoyer', () => {
    const component = open();
    photo(component, 0);
    uploads[0].error({ status: 0 });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Photo non envoyée.');

    component.retryPhoto(component.items[0]);
    uploads[1].next('/api/uploads/3.jpg');
    expect(component.items[0].photoUrl).toBe('/api/uploads/3.jpg');
    expect(component.failedPhotoCount).toBe(0);
  });

  it('rouvre une saisie interrompue au même point, et l\'oublie une fois enregistrée', () => {
    let component = open();
    component.startFlashcard();
    component.flashcardSetStatus('GREEN');
    component.flashcardSetStatus('RED');
    component.items[1].notes = 'Plaquettes à 2 mm';
    fixture.detectChanges();
    fixture.destroy();

    component = open();
    expect(component.flashcardMode).toBeTrue();
    expect(component.flashcardIndex).toBe(1);
    expect(component.items[1].notes).toBe('Plaquettes à 2 mm');

    component.closeFlashcard();
    component.saveReport();
    fixture.detectChanges();
    expect(component.hasUnsavedChanges).toBeFalse();
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it('laisse choisir quand le rapport a été enregistré ailleurs entre-temps', () => {
    open().items[0].status = 'RED';
    fixture.detectChanges();
    fixture.destroy();
    service.getReport.and.returnValue(of(reportWith(item('c', 'Freins avant', 'GREEN'))));

    const component = open();
    expect(component.items[0].status).toBe('GREEN');
    expect(fixture.nativeElement.textContent).toContain('enregistré ailleurs');
    component.useOutdatedDraft();
    expect(component.items[0].status).toBe('RED');
  });

  it('n\'affiche pas une grille vide quand le rapport ne charge pas', () => {
    service.getReport.and.returnValue(throwError(() => ({ status: 500 })));
    const component = open();
    expect(component.items).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('n\'a pas pu être chargé');
    expect(fixture.nativeElement.textContent).not.toContain('Enregistrer');
  });

  it('enregistre ce qui est à l\'écran avant d\'envoyer au client', () => {
    service.sendToClient.and.returnValue(of(reportWith()));
    const component = open();
    component.markRemainingGreen();
    component.sendToClient();
    expect(service.saveReport.calls.mostRecent().args[2].items.every(i => i.status === 'GREEN')).toBeTrue();
    expect(service.sendToClient).toHaveBeenCalled();
  });

  it('retire du devis un point orange corrigé en bon état', () => {
    const component = open();
    component.setStatus(component.items[0], 'ORANGE');
    component.setStatus(component.items[0], 'GREEN');
    expect(component.items[0].includeInQuote).toBeFalse();
  });

  it('garde un point écarté du devis quand il passe d\'orange à rouge', () => {
    const component = open();
    component.setStatus(component.items[0], 'ORANGE');
    expect(component.items[0].includeInQuote).toBeTrue();
    component.items[0].includeInQuote = false;
    component.setStatus(component.items[0], 'RED');
    expect(component.items[0].includeInQuote).toBeFalse();
  });

  it('ne crée pas de devis quand tous les points sont écartés', () => {
    const component = open();
    component.setStatus(component.items[0], 'RED');
    component.items[0].includeInQuote = false;
    component.generateQuote();
    expect(service.saveReport).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledWith('Cochez « Inclure dans le devis » sur au moins un point.');
  });

  it('ne garde rien sur l\'appareil d\'un admin en « voir en tant que »', () => {
    impersonating = true;
    open().items[0].status = 'RED';
    fixture.detectChanges();
    expect(localStorage.getItem(KEY)).toBeNull();
  });

  it('oublie une saisie de plus de 7 jours', () => {
    localStorage.setItem(KEY, JSON.stringify({
      base: 'r1,a,b', savedAt: Date.now() - 8 * 86_400_000, notes: '', position: null, items: [item('a', 'Freins avant', 'RED')]
    }));
    expect(open().items[0].status).toBe('UNCHECKED');
    expect(localStorage.getItem(KEY)).toBeNull();
  });
});
