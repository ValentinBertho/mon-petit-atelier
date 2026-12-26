import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Garage } from '../../core/models/garage.model';
import { AuthService } from '../../core/services/auth.service';
import { FileUploadService } from '../../core/services/file-upload.service';
import { GarageService } from '../../core/services/garage.service';
import { ModuleService } from '../../core/services/module.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../shared/services/confirm-dialog.service';
import { MyPageComponent } from './my-page.component';

describe('MyPageComponent', () => {
  const garage = {
    id: 'g1', name: 'Garage des Tilleuls', slug: 'garage-des-tilleuls', garageType: 'AUTO', zipCode: '49000',
    addressLine1: '27 rue des Tilleuls', logoUrl: '/logo.png', description: 'Toutes marques'
  } as Garage;
  let garageService: jasmine.SpyObj<GarageService>;
  let toast: jasmine.SpyObj<ToastService>;
  let confirmDialog: jasmine.SpyObj<ConfirmDialogService>;

  function open(saved: Partial<Garage> = {}): MyPageComponent {
    garageService = jasmine.createSpyObj('GarageService', ['getGarage', 'updatePublicPage']);
    garageService.getGarage.and.returnValue(of({ ...garage, ...saved }));
    garageService.updatePublicPage.and.callFake((_id, page) => of({ ...garage, ...page } as Garage));
    toast = jasmine.createSpyObj('ToastService', ['success', 'error']);
    confirmDialog = jasmine.createSpyObj('ConfirmDialogService', ['confirm']);
    TestBed.configureTestingModule({
      imports: [MyPageComponent],
      providers: [
        provideRouter([]),
        { provide: GarageService, useValue: garageService },
        { provide: AuthService, useValue: { getGarageId: () => 'g1', isLoggedIn: () => true } },
        { provide: FileUploadService, useValue: { uploadPhoto: () => of('/photo.jpg') } },
        { provide: ModuleService, useValue: { hasBooking: true, hasCommercial: true } },
        { provide: ToastService, useValue: toast },
        { provide: ConfirmDialogService, useValue: confirmDialog }
      ]
    });
    const fixture = TestBed.createComponent(MyPageComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('sans réglage, montre la façade proposée et n\'enregistre que ce qui change', () => {
    const page = open();
    expect(page.changed).toBeFalse();
    page.set('accent', '#1D4FA8');
    page.save();
    const sent = garageService.updatePublicPage.calls.mostRecent().args[1];
    expect(sent.facade?.accent).toBe('#1D4FA8');
    expect(sent.logoUrl).toBe('/logo.png');
    expect(sent.description).toBe('Toutes marques');
    expect(toast.success).toHaveBeenCalled();
    expect(page.changed).toBeFalse();
  });

  it('garde le bloc à partager hors de la grille de l\'aperçu, qui le recouvrirait au défilement', () => {
    open();
    const element = document.querySelector('.mp-share');
    expect(element).not.toBeNull();
    expect(element!.closest('.mp-grid')).toBeNull();
  });

  it('revient à la photo gardée après un passage par le dessin', () => {
    const page = open({ coverPhotoUrl: '/atelier.jpg' });
    page.showDrawing();
    expect(page.photoUrl).toBeNull();
    page.showPhoto(document.createElement('input'));
    expect(page.photoUrl).toBe('/atelier.jpg');
  });

  it('un enregistrement refusé garde les changements à l\'écran', () => {
    const page = open();
    page.set('signText', 'Chez Paul');
    garageService.updatePublicPage.and.returnValue(throwError(() => ({ error: { message: 'Couleur inconnue' } })));
    page.save();
    expect(toast.error).toHaveBeenCalledWith('Couleur inconnue');
    expect(page.current.signText).toBe('Chez Paul');
    expect(page.changed).toBeTrue();
  });

  it('ne demande confirmation pour partir que s\'il reste des changements', () => {
    const page = open();
    expect(page.confirmLeaving()).toBeTrue();
    page.surprise();
    page.confirmLeaving();
    expect(confirmDialog.confirm).toHaveBeenCalled();
  });
});
