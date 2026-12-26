import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { CashJournal } from '../../../core/models/cash-journal.model';
import { AuthService } from '../../../core/services/auth.service';
import { CashJournalService } from '../../../core/services/cash-journal.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { CashJournalComponent } from './cash-journal.component';

registerLocaleData(localeFr);

const totals = {
  invoices: 2, creditNotes: 0, salesHt: 200, salesTva: 40, salesTtc: 240, payments: 2, reversals: 1,
  collected: 120, collectedByMethod: { CB: 0, ESPECES: 120 }
};
const journal: CashJournal = {
  from: '2026-01-01', to: '2026-12-31', openedAt: '2026-12-22T21:00:00+01:00', moduleVersion: '1', records: 6,
  period: totals, sinceOpening: totals, issues: [], archives: []
};

describe('CashJournalComponent', () => {
  let service: jasmine.SpyObj<CashJournalService>;
  let toast: jasmine.SpyObj<ToastService>;
  let fixture: ComponentFixture<CashJournalComponent>;

  function create(): void {
    fixture = TestBed.createComponent(CashJournalComponent);
    fixture.detectChanges();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj('CashJournalService', ['getJournal', 'createArchive']);
    toast = jasmine.createSpyObj('ToastService', ['success', 'error']);
    service.getJournal.and.returnValue(of(journal));
    TestBed.configureTestingModule({
      imports: [CashJournalComponent],
      providers: [
        { provide: CashJournalService, useValue: service },
        { provide: ToastService, useValue: toast },
        { provide: AuthService, useValue: { getGarageId: () => 'g1' } },
      ]
    });
  });

  it('ouvre l\'année en cours et tait un mode dont le total est nul', () => {
    create();
    const year = new Date().getFullYear();
    expect(service.getJournal.calls.mostRecent().args[1]).toBe(`${year}-01-01`);
    expect(fixture.componentInstance.methods).toEqual([{ label: 'Espèces', amount: 120 }]);
    expect(fixture.nativeElement.textContent).toContain('aucun enregistrement manquant ni modifié');
  });

  it('montre les anomalies au lieu de dire que tout va bien', () => {
    service.getJournal.and.returnValue(of({ ...journal, issues: ['Ligne 3 absente du journal.'] }));
    create();
    expect(fixture.nativeElement.textContent).toContain('Ligne 3 absente du journal.');
    expect(fixture.nativeElement.textContent).not.toContain('aucun enregistrement manquant');
  });

  it('n\'affiche ni zéro ni contrôle réussi quand le chargement échoue', () => {
    service.getJournal.and.returnValue(throwError(() => new Error()));
    create();
    expect(toast.error).toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('.cash-cards')).toBeNull();
    expect(fixture.nativeElement.querySelector('.cash-check')).toBeNull();
  });

  it('n\'interroge pas l\'API sur une période à l\'envers', () => {
    create();
    service.getJournal.calls.reset();
    fixture.componentInstance.from = '2026-12-31';
    fixture.componentInstance.to = '2026-01-01';
    fixture.componentInstance.load();
    fixture.componentInstance.downloadArchive();
    expect(service.getJournal).not.toHaveBeenCalled();
    expect(service.createArchive).not.toHaveBeenCalled();
  });
});
