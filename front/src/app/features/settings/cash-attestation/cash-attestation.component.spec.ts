import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { PUBLISHER, Publisher, canIssueCashAttestation } from '../../../core/legal/publisher';
import { CashJournal } from '../../../core/models/cash-journal.model';
import { AuthService } from '../../../core/services/auth.service';
import { CashJournalService } from '../../../core/services/cash-journal.service';
import { GarageService } from '../../../core/services/garage.service';
import { CashAttestationComponent } from './cash-attestation.component';

registerLocaleData(localeFr);

const company: Partial<Publisher> = {
  name: 'Atelier Logiciel SAS', legalForm: 'SAS', siren: '123456789', address: '1 rue des Essais, 56000 Vannes',
  signatory: 'Alex Martin', signatoryTitle: 'Président', signatureCity: 'Vannes',
};
const totals = { invoices: 0, creditNotes: 0, salesHt: 0, salesTva: 0, salesTtc: 0, payments: 0, reversals: 0, collected: 0, collectedByMethod: {} };
const journal: CashJournal = {
  from: '2026-12-26', to: '2026-12-26', openedAt: '2026-12-23T09:00:00+01:00', moduleVersion: '1', records: 3,
  period: totals, sinceOpening: totals, issues: [], archives: []
};

describe('CashAttestationComponent', () => {
  const original = { ...PUBLISHER };
  let journalService: jasmine.SpyObj<CashJournalService>;

  beforeEach(() => {
    journalService = jasmine.createSpyObj('CashJournalService', ['getJournal']);
    journalService.getJournal.and.returnValue(of(journal));
    TestBed.configureTestingModule({
      imports: [CashAttestationComponent],
      providers: [
        provideRouter([]),
        { provide: CashJournalService, useValue: journalService },
        { provide: GarageService, useValue: { getGarage: () => of({ name: 'Garage des Essais', siret: '98765432100012', addressLine1: '3 place du Marché', zipCode: '44000', city: 'Nantes' }) } },
        { provide: AuthService, useValue: { getGarageId: () => 'g1' } },
      ]
    });
  });

  afterEach(() => Object.assign(PUBLISHER, original));

  it('reste indisponible tant que la société de l\'éditeur n\'est pas renseignée', () => {
    Object.assign(PUBLISHER, { siren: '' });
    const fixture = TestBed.createComponent(CashAttestationComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('pas encore disponible');
    expect(journalService.getJournal).not.toHaveBeenCalled();
  });

  it('préremplit les deux volets avec l\'éditeur, la version et l\'atelier', () => {
    Object.assign(PUBLISHER, company);
    expect(canIssueCashAttestation()).toBeTrue();
    const fixture = TestBed.createComponent(CashAttestationComponent);
    fixture.detectChanges();
    const text: string = fixture.nativeElement.textContent;
    expect(text).toContain('SIREN 123 456 789');
    expect(text).toContain('mis sur le marché à compter du 22/12/2026');
    expect(text).toContain('module d\'encaissement 1');
    expect(text).toContain('Garage des Essais');
    expect(text).toContain('3 place du Marché, 44000 Nantes');
    expect(text).toContain('depuis le 23/12/2026');
  });

  it('ne propose rien pour une version du module sans date de mise sur le marché', () => {
    Object.assign(PUBLISHER, company);
    journalService.getJournal.and.returnValue(of({ ...journal, moduleVersion: '2' }));
    const fixture = TestBed.createComponent(CashAttestationComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('vient de changer de version');
    expect(fixture.nativeElement.textContent).not.toContain('Volet 1');
  });
});
