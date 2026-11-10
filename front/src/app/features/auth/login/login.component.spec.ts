import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { LoginComponent } from './login.component';
import { AuthService } from '../../../core/services/auth.service';
import { AuthResponse } from '../../../core/models/user.model';

describe('LoginComponent — double authentification des admins', () => {
  let auth: jasmine.SpyObj<AuthService>;
  let component: LoginComponent;
  let router: Router;

  beforeEach(() => {
    auth = jasmine.createSpyObj<AuthService>('AuthService',
      ['login', 'setupMfa', 'verifyMfa', 'isLoggedIn', 'getCurrentUser']);
    auth.isLoggedIn.and.returnValue(false);
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    component = TestBed.createComponent(LoginComponent).componentInstance;
    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.resolveTo(true);
    component.email = 'admin@monpetitatelier.fr';
    component.password = 'secret';
  });

  it('un gérant est redirigé dès le mot de passe', () => {
    auth.login.and.returnValue(of({ role: 'GARAGE_OWNER', token: 't' } as AuthResponse));
    auth.getCurrentUser.and.returnValue({ role: 'GARAGE_OWNER' } as AuthResponse);

    component.login();

    expect(component.step).toBe('password');
    expect(router.navigate).toHaveBeenCalledWith(['/dashboard']);
  });

  it('un admin déjà équipé doit saisir son code avant toute redirection', () => {
    auth.login.and.returnValue(of({ mfaRequired: true, mfaSetupRequired: false, mfaToken: 'm' } as AuthResponse));

    component.login();

    expect(component.step).toBe('mfa');
    expect(component.mfaSetup).toBeNull();
    expect(auth.setupMfa).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('un admin sans application voit le QR code, puis le code ouvre la session', () => {
    auth.login.and.returnValue(of({ mfaRequired: true, mfaSetupRequired: true, mfaToken: 'm' } as AuthResponse));
    auth.setupMfa.and.returnValue(of({ otpauthUri: 'otpauth://x', qrCodeDataUrl: 'data:image/png;base64,AA', secret: 'ABC' }));
    auth.verifyMfa.and.returnValue(of({ role: 'ADMIN', token: 't' } as AuthResponse));
    auth.getCurrentUser.and.returnValue({ role: 'ADMIN' } as AuthResponse);

    component.login();
    expect(component.mfaSetup?.secret).toBe('ABC');

    component.mfaCode = '123 456';
    component.verifyMfa();

    expect(auth.verifyMfa).toHaveBeenCalledWith('m', '123456');
    expect(router.navigate).toHaveBeenCalledWith(['/admin/dashboard']);
  });
});
