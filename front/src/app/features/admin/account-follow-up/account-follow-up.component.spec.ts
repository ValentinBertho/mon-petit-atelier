import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AccountFollowUpComponent } from './account-follow-up.component';
import { AdminAccountService, scoreLevel } from '../../../core/services/admin-account.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

describe('AccountFollowUpComponent', () => {
  let api: jasmine.SpyObj<AdminAccountService>;

  function render() {
    TestBed.configureTestingModule({
      imports: [AccountFollowUpComponent],
      providers: [
        provideRouter([]),
        { provide: AdminAccountService, useValue: api },
        { provide: ConfirmDialogService, useValue: { confirm: () => Promise.resolve(true) } },
      ],
    });
    const fixture = TestBed.createComponent(AccountFollowUpComponent);
    fixture.componentRef.setInput('garageId', 'g1');
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    api = jasmine.createSpyObj<AdminAccountService>('AdminAccountService', [
      'score', 'timeline', 'notes', 'reminders', 'templates', 'garageTags', 'allTags', 'sendTemplate', 'preview'
    ]);
    api.score.and.returnValue(of({ garageId: 'g1', score: 72, unavailable: [], reasons: [
      { key: 'onboarding', label: 'Démarrage terminé', points: 15, max: 15, ok: true, detail: 'Assistant terminé' }
    ] }));
    api.timeline.and.returnValue(of({ events: [], unavailable: [] }));
    api.notes.and.returnValue(of([]));
    api.reminders.and.returnValue(of([]));
    api.templates.and.returnValue(of([]));
    api.garageTags.and.returnValue(of([]));
    api.allTags.and.returnValue(of([]));
  });

  it('un bloc en erreur le dit et propose de réessayer, sans montrer un score de zéro', () => {
    api.score.and.returnValue(throwError(() => new Error('500')));
    const el: HTMLElement = render().nativeElement;
    const scoreBlock = el.querySelector('[aria-labelledby="af-score-title"]')!;
    expect(scoreBlock.textContent).toContain('Bloc indisponible');
    expect(scoreBlock.querySelector('.af-score-value')).toBeNull();
    // Les autres blocs se chargent quand même
    expect(el.querySelector('[aria-labelledby="af-notes-title"]')!.textContent).toContain('Aucune note');
  });

  it("l'envoi d'un e-mail type ne transmet que l'objet et le texte", () => {
    api.sendTemplate.and.returnValue(of({ conversationId: 'c1', to: 'yann@example.fr', sent: true }));
    const c = render().componentInstance;
    c.selectedTemplate = 'welcome';
    c.draft = { templateKey: 'welcome', to: 'pirate@example.com', toName: 'X', subject: 'Bienvenue', body: 'Bonjour' };
    c.sendDraft();
    expect(api.sendTemplate).toHaveBeenCalledOnceWith('g1', 'welcome', 'Bienvenue', 'Bonjour');
    expect(c.lastSentConversation).toBe('c1');
  });

  it('le score se lit en couleur : solide, moyen, fragile, inconnu', () => {
    expect(scoreLevel(85)).toBe('good');
    expect(scoreLevel(50)).toBe('mid');
    expect(scoreLevel(10)).toBe('low');
    expect(scoreLevel(null)).toBe('none');
  });
});
