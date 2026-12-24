import { Component, HostListener, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { QRCodeComponent } from 'angularx-qrcode';
import {
  ACCENTS, BUILDINGS, DOORS, Facade, FacadeGarage, SIGNS, SIGN_FONTS, WALLS, defaultFacade, inkOn, splitName
} from '../../core/facade/facade.mjs';
import { Garage } from '../../core/models/garage.model';
import { AuthService } from '../../core/services/auth.service';
import { FileUploadService } from '../../core/services/file-upload.service';
import { GarageService } from '../../core/services/garage.service';
import { ModuleService } from '../../core/services/module.service';
import { FacadeComponent } from '../../shared/components/facade/facade.component';
import { ConfirmDialogService } from '../../shared/services/confirm-dialog.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { VideoHelpComponent } from '../../shared/components/video-help/video-help.component';

const options = (labels: Record<string, string>) => Object.entries(labels).map(([value, label]) => ({ value, label }));
const pick = <T>(values: T[]): T => values[Math.floor(Math.random() * values.length)];

/** « Ma page » : tout ce que les clients voient de l'atelier, avec l'aperçu qui suit chaque réglage. */
@Component({
  selector: 'app-my-page',
  standalone: true,
  imports: [FormsModule, RouterLink, QRCodeComponent, FacadeComponent, VideoHelpComponent],
  templateUrl: './my-page.component.html',
  styleUrl: './my-page.component.scss'
})
export class MyPageComponent implements OnInit {
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private uploadService = inject(FileUploadService);
  private toast = inject(ToastService);
  private confirmDialog = inject(ConfirmDialogService);
  modules = inject(ModuleService);

  readonly buildings = options(BUILDINGS);
  readonly signs = options(SIGNS);
  readonly accents = options(ACCENTS);
  readonly walls = options(WALLS);
  readonly doors = options(DOORS);

  garage: Garage | null = null;
  loadFailed = false;
  saving = false;
  uploading: 'logo' | 'photo' | null = null;
  changed = false;

  /** Façade choisie. `null` : celle que le site propose. */
  facade: Facade | null = null;
  photoUrl: string | null = null;
  /** Photo gardée de côté quand on repasse au dessin, tant qu'on n'a pas quitté l'écran. */
  private lastPhotoUrl: string | null = null;
  logoUrl: string | null = null;
  description = '';
  certifications = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loadFailed = false;
    this.garageService.getGarage(this.authService.getGarageId()!).subscribe({
      next: garage => this.show(garage),
      error: () => (this.loadFailed = true)
    });
  }

  private show(garage: Garage): void {
    this.garage = garage;
    this.facade = garage.facade ?? null;
    this.photoUrl = this.lastPhotoUrl = garage.coverPhotoUrl ?? null;
    this.logoUrl = garage.logoUrl ?? null;
    this.description = garage.description ?? '';
    this.certifications = garage.certifications ?? '';
    this.changed = false;
  }

  get isBike(): boolean { return this.garage?.garageType === 'CYCLE'; }
  get current(): Facade { return this.facade ?? defaultFacade(this.garage!); }

  /** Le garage tel que l'aperçu le dessine. Recalculé seulement quand un réglage change. */
  private drawnFor?: string;
  private drawn!: FacadeGarage;
  private thumbs: Record<string, FacadeGarage> = {};
  get preview(): FacadeGarage {
    const facade = this.current;
    const key = JSON.stringify(facade);
    if (key !== this.drawnFor) {
      this.drawnFor = key;
      this.drawn = { ...this.garage!, facade };
      this.thumbs = Object.fromEntries(this.buildings.map(({ value }) =>
        [value, { ...this.garage!, facade: { ...facade, building: value as Facade['building'], signText: ' ' } }]));
    }
    return this.drawn;
  }
  thumb(building: string): FacadeGarage {
    return this.preview && this.thumbs[building];
  }

  signStyle(sign: string): Record<string, string> {
    const { accent } = this.current;
    const font = SIGN_FONTS[sign as Facade['sign']];
    const [background, color] = {
      PAINTED: [accent, inkOn(accent)], DECO: ['#F6EAD2', accent], NEON: ['#26221E', '#FFD9A6'], MODERN: ['#fff', '#1B1612']
    }[sign as Facade['sign']];
    return {
      background, color, 'font-family': `${font.family}, sans-serif`, 'font-weight': String(font.weight),
      'text-transform': font.uppercase ? 'uppercase' : 'none'
    };
  }
  /** Le mot qui compte : « Tilleuls » pour « Garage des Tilleuls ». */
  get signWord(): string {
    return splitName(this.current.signText || this.garage!.name)[1];
  }

  set<K extends keyof Facade>(key: K, value: Facade[K] | string): void {
    this.facade = { ...this.current, [key]: value };
    this.changed = true;
  }

  surprise(): void {
    this.facade = {
      ...this.current,
      building: this.isBike ? 'TOWNHOUSE' : pick(this.buildings).value as Facade['building'],
      sign: pick(this.signs).value as Facade['sign'],
      accent: pick(this.accents).value,
      wall: pick(this.walls).value,
      door: pick(this.doors).value
    };
    this.changed = true;
  }

  reset(): void {
    this.facade = null;
    this.changed = true;
  }

  showDrawing(): void {
    if (!this.photoUrl) return;
    this.photoUrl = null;
    this.changed = true;
  }

  showPhoto(input: HTMLInputElement): void {
    if (this.photoUrl) return;
    if (!this.lastPhotoUrl) { input.click(); return; }
    this.photoUrl = this.lastPhotoUrl;
    this.changed = true;
  }

  upload(event: Event, kind: 'logo' | 'photo'): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    this.uploading = kind;
    (kind === 'photo' ? this.uploadService.uploadPhoto(file) : this.uploadService.upload(file)).subscribe({
      next: url => {
        this.uploading = null;
        this.changed = true;
        if (kind === 'photo') this.photoUrl = this.lastPhotoUrl = url;
        else this.logoUrl = url;
      },
      error: err => {
        this.uploading = null;
        this.toast.error(err.error?.message || "L'image n'a pas pu être envoyée.");
      }
    });
  }

  removeLogo(): void {
    this.logoUrl = null;
    this.changed = true;
  }

  save(): void {
    this.saving = true;
    this.garageService.updatePublicPage(this.garage!.id, {
      facade: this.facade,
      coverPhotoUrl: this.photoUrl,
      logoUrl: this.logoUrl,
      description: this.description,
      certifications: this.certifications
    }).subscribe({
      next: garage => {
        this.saving = false;
        this.show(garage);
        this.toast.success('Votre page est à jour.');
      },
      error: err => {
        this.saving = false;
        this.toast.error(err.error?.message || "Votre page n'a pas pu être enregistrée.");
      }
    });
  }

  /** Session expirée : on ne retient personne, la connexion attend. */
  confirmLeaving(): boolean | Promise<boolean> {
    if (!this.changed || !this.authService.isLoggedIn()) return true;
    return this.confirmDialog.confirm({
      title: 'Quitter sans enregistrer ?', message: 'Vos changements sur votre page seront perdus.',
      confirmLabel: 'Quitter', cancelLabel: 'Rester'
    });
  }

  @HostListener('window:beforeunload', ['$event'])
  warnBeforeLeaving(event: BeforeUnloadEvent): void {
    if (this.changed) event.preventDefault();
  }

  get publicUrl(): string {
    return `${window.location.origin}/garage/${this.garage!.slug}`;
  }

  copyLink(): void {
    navigator.clipboard.writeText(this.publicUrl).then(
      () => this.toast.success('Lien copié.'),
      () => this.toast.error('Copiez le lien affiché à la main.')
    );
  }

  downloadQrCode(box: HTMLElement): void {
    const link = document.createElement('a');
    link.download = `qr-code-${this.garage!.slug}.png`;
    link.href = box.querySelector('canvas')!.toDataURL('image/png');
    link.click();
  }
}
