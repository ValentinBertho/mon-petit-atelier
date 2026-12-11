import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { BehaviorSubject, of } from 'rxjs';
import { NpsPromptComponent } from './nps-prompt.component';
import { AuthService } from '../../../core/services/auth.service';
import { NpsService } from '../../../core/services/nps.service';
import { ToastService } from '../toast/toast.service';

describe('NpsPromptComponent', () => {
  let user$: BehaviorSubject<any>;
  let nps: jasmine.SpyObj<NpsService>;
  let fixture: ComponentFixture<NpsPromptComponent>;

  beforeEach(() => {
    user$ = new BehaviorSubject<any>(null);
    nps = jasmine.createSpyObj<NpsService>('NpsService', ['shouldAsk', 'answer', 'dismiss']);
    nps.shouldAsk.and.returnValue(of(true));
    nps.answer.and.returnValue(of(undefined));
    nps.dismiss.and.returnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [NpsPromptComponent],
      providers: [
        { provide: AuthService, useValue: { currentUser$: user$ } },
        { provide: NpsService, useValue: nps },
        { provide: ToastService, useValue: jasmine.createSpyObj('ToastService', ['success', 'error']) }
      ]
    });
    fixture = TestBed.createComponent(NpsPromptComponent);
    fixture.detectChanges();
  });

  it('demande au serveur pour un gérant, après un délai', fakeAsync(() => {
    user$.next({ role: 'GARAGE_OWNER', email: 'g@test.fr' });
    tick(5_000);
    expect(nps.shouldAsk).not.toHaveBeenCalled();
    tick(20_000);
    expect(nps.shouldAsk).toHaveBeenCalledTimes(1);
    expect(fixture.componentInstance.visible).toBeTrue();
  }));

  it('ne demande jamais pour un mécanicien, un essai ou un « voir en tant que »', fakeAsync(() => {
    user$.next({ role: 'MECHANIC', email: 'm@test.fr' });
    user$.next({ role: 'GARAGE_OWNER', email: 'e@test.fr', demoExpiresAt: '2026-12-12T10:00:00' });
    user$.next({ role: 'GARAGE_OWNER', email: 'o@test.fr', impersonatedBy: 'admin@test.fr' });
    tick(60_000);
    expect(nps.shouldAsk).not.toHaveBeenCalled();
  }));

  it('« Plus tard » referme la carte et le dit au serveur', fakeAsync(() => {
    user$.next({ role: 'GARAGE_OWNER', email: 'g@test.fr' });
    tick(20_000);
    fixture.componentInstance.later();
    expect(fixture.componentInstance.visible).toBeFalse();
    expect(nps.dismiss).toHaveBeenCalled();
  }));
});
