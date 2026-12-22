import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of, switchMap, tap, throwError } from 'rxjs';
import { GarageService } from '../../core/services/garage.service';
import { AuthService } from '../../core/services/auth.service';
import { AvailabilityService } from '../../core/services/availability.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { Availability } from '../../core/models/appointment.model';
import { Garage } from '../../core/models/garage.model';
import { defaultLaborRateFor, servicePresetsFor } from '../../core/models/service-presets';

interface ServicePreset {
  name: string;
  description: string;
  durationMinutes: number;
  estimatedPrice: number;
  category?: string;
  selected: boolean;
}

interface DaySchedule {
  /** Nom du jour attendu par l'API : un nombre y serait lu comme un rang à partir de lundi = 0. */
  dayOfWeek: string;
  label: string;
  active: boolean;
  startTime: string;
  endTime: string;
}

interface TimeRange { startTime: string; endTime: string; }

/** Où aller une fois l'assistant terminé. */
type FinishTarget = '/dashboard' | '/clients/import';

/**
 * Plages d'ouverture d'un jour : la pause de midi coupe la journée en deux plages
 * (8 h - 12 h et 14 h - 18 h). Une demi-journée qui ne la chevauche pas reste entière.
 * Heures au format « HH:mm », comparées comme du texte.
 */
export function splitForLunchBreak(day: TimeRange, lunch: TimeRange | null): TimeRange[] {
  const { startTime, endTime } = day;
  if (!lunch || lunch.startTime >= endTime || lunch.endTime <= startTime) {
    return [{ startTime, endTime }];
  }
  const ranges: TimeRange[] = [];
  if (startTime < lunch.startTime) ranges.push({ startTime, endTime: lunch.startTime });
  if (lunch.endTime < endTime) ranges.push({ startTime: lunch.endTime, endTime });
  return ranges;
}

@Component({
  selector: 'app-onboarding-wizard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './onboarding-wizard.component.html',
  styleUrl: './onboarding-wizard.component.scss'
})
export class OnboardingWizardComponent implements OnInit {
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private availabilityService = inject(AvailabilityService);
  private toastService = inject(ToastService);
  private router = inject(Router);
  private host = inject<ElementRef<HTMLElement>>(ElementRef);

  step = 1;
  totalSteps = 5;
  saving = false;
  garage: Garage | null = null;

  // Step 2 — Garage info
  garageInfo = { name: '', garageType: 'AUTO', siret: '', legalForm: '', phone: '', email: '', addressLine1: '', zipCode: '', city: '', mediatorName: '', mediatorUrl: '' };

  // Step 3 — Services
  servicePresets: ServicePreset[] = this.presetsFor(null);
  customService = { name: '', durationMinutes: 60, estimatedPrice: 0 };
  showCustomService = false;
  /** Taux horaire HT ajouté aux tarifs (ligne « Main d'œuvre »). Vide = rien d'ajouté. */
  laborRate: number | null = defaultLaborRateFor(null);
  private laborRateSaved = false;
  /** Prestations déjà créées : revenir à l'étape, réessayer ou recharger la page ne les recrée pas. */
  private savedServiceNames = new Set<string>();

  // Step 4 — Schedule
  schedule: DaySchedule[] = [
    { dayOfWeek: 'MONDAY', label: 'Lundi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 'TUESDAY', label: 'Mardi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 'WEDNESDAY', label: 'Mercredi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 'THURSDAY', label: 'Jeudi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 'FRIDAY', label: 'Vendredi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 'SATURDAY', label: 'Samedi', active: false, startTime: '08:00', endTime: '12:00' },
    { dayOfWeek: 'SUNDAY', label: 'Dimanche', active: false, startTime: '08:00', endTime: '12:00' },
  ];
  /** Pause de midi : aucun rendez-vous en ligne pendant ce temps. */
  lunchBreak = { enabled: true, startTime: '12:00', endTime: '14:00' };
  /** Plages déjà enregistrées : on ne crée que ce qui manque, on retire ce qui a changé. */
  private savedRanges: Availability[] = [];
  /** Horaires trouvés à l'ouverture : le démarrage rapide ne les remplace pas par ceux proposés. */
  hoursAlreadySet = false;

  /** Un atelier vélo démarre avec des prestations de vélo, pas une vidange. Les plus courantes sont cochées. */
  private presetsFor(garageType: string | null | undefined): ServicePreset[] {
    return servicePresetsFor(garageType).map(p => ({ ...p, selected: !!p.preselected }));
  }

  get garageId(): string | null { return this.authService.getGarageId(); }
  get selectedServices(): ServicePreset[] { return this.servicePresets.filter(s => s.selected); }
  get publicUrl(): string { return this.garage?.slug ? `${window.location.origin}/garage/${this.garage.slug}` : ''; }
  get progress(): number { return ((this.step - 1) / (this.totalSteps - 1)) * 100; }

  ngOnInit(): void {
    const id = this.garageId;
    if (!id) { this.router.navigate(['/dashboard']); return; }
    forkJoin({
      garage: this.garageService.getGarage(id),
      prices: this.garageService.getCatalogItems(id, true),
      ranges: this.availabilityService.getAvailabilities(id)
    }).subscribe({
      next: ({ garage: g, prices, ranges }) => {
        if (g.onboardingCompleted) { this.router.navigate(['/dashboard']); return; }
        prices.forEach(p => this.savedServiceNames.add(p.name));
        this.laborRateSaved = prices.some(p => p.lineType === 'LABOR');
        this.savedRanges = ranges;
        this.hoursAlreadySet = ranges.length > 0;
        this.garageInfo = {
          name: g.name || '',
          garageType: g.garageType || 'AUTO',
          siret: g.siret || '',
          legalForm: g.legalForm || '',
          phone: g.phone || '',
          email: g.email || '',
          addressLine1: g.addressLine1 || '',
          zipCode: g.zipCode || '',
          city: g.city || '',
          mediatorName: g.mediatorName || '',
          mediatorUrl: g.mediatorUrl || ''
        };
        this.onGarageTypeChange();
        this.garage = g;
      },
      error: () => this.router.navigate(['/dashboard'])
    });
  }

  /** Prestations et taux horaire proposés dépendent de l'activité. */
  onGarageTypeChange(): void {
    this.servicePresets = this.presetsFor(this.garageInfo.garageType);
    this.laborRate = defaultLaborRateFor(this.garageInfo.garageType);
  }

  /** Trois champs, le reste est rempli d'office. Les horaires proposés ne remplacent pas ceux déjà saisis. */
  quickStart(): void {
    const id = this.garageId;
    if (!id || !this.garage || !this.infoValid || this.saving) return;
    this.saving = true;
    this.saveGarageInfo(id).pipe(
      switchMap(() => this.saveServices(id)),
      switchMap(() => this.hoursAlreadySet ? of(undefined) : this.saveSchedule(id))
    ).subscribe({
      next: () => { this.saving = false; this.step = this.totalSteps; this.host.nativeElement.scrollIntoView(); },
      error: (err: unknown) => {
        this.saving = false;
        this.toastService.error(this.siretTaken(err) ?? 'L\'atelier n\'est pas encore prêt. Réessayez : ce qui est déjà enregistré ne sera pas créé deux fois.');
      }
    });
  }

  /** Chemin détaillé : informations, prestations et horaires un par un. */
  openDetails(): void { this.step = 2; }

  next(): void {
    const id = this.garageId;
    if (!id || this.saving) return;
    if (this.step === 2 && this.infoValid) {
      this.saveStep(this.saveGarageInfo(id), 'Erreur lors de la sauvegarde.');
    } else if (this.step === 3) {
      this.saveStep(this.saveServices(id), 'Erreur lors de la création des prestations.');
    } else if (this.step === 4 && this.step4Valid) {
      this.saveStep(this.saveSchedule(id), 'Erreur lors de la sauvegarde des horaires.');
    }
  }

  private saveStep(request: Observable<unknown>, errorMessage: string): void {
    this.saving = true;
    request.subscribe({
      next: () => { this.saving = false; this.step++; },
      error: (err: unknown) => { this.saving = false; this.toastService.error(this.siretTaken(err) ?? errorMessage); }
    });
  }

  private siretTaken(err: unknown): string | null {
    return err instanceof HttpErrorResponse && err.status === 409 && this.garageInfo.siret.trim()
      ? 'Ce SIRET est déjà celui d\'un autre atelier. Corrigez-le, ou laissez-le vide pour l\'instant.' : null;
  }

  prev(): void { if (this.step > 1) this.step--; }

  /** Le SIRET n'est pas exigé ici : « À traiter » le réclame ensuite, avant la première facture. */
  get infoValid(): boolean { return !!this.garageInfo.name?.trim(); }

  /** Étape 4 : au moins un jour d'ouverture, sinon aucun créneau réservable. */
  get step4Valid(): boolean {
    const lunchOk = !this.lunchBreak.enabled
      || (!!this.lunchBreak.startTime && !!this.lunchBreak.endTime && this.lunchBreak.startTime < this.lunchBreak.endTime);
    return lunchOk && this.schedule.some(d => d.active && !!d.startTime && !!d.endTime);
  }

  openingRanges(day: DaySchedule): TimeRange[] {
    return splitForLunchBreak(day, this.lunchBreak.enabled ? this.lunchBreak : null);
  }

  private saveGarageInfo(id: string): Observable<Garage> {
    return this.garageService.updateGarage(id, {
      ...this.garage!,
      ...this.garageInfo,
      allowedTvaRates: this.garage!.allowedTvaRates
    }).pipe(tap(g => {
      this.garage = g;
      this.authService.updateGarageType(g.garageType);
    }));
  }

  private saveServices(id: string): Observable<void> {
    const requests: Observable<unknown>[] = this.selectedServices
      .filter(s => !this.savedServiceNames.has(s.name))
      .map(s => this.garageService.addService(id, {
        name: s.name, description: s.description, durationMinutes: s.durationMinutes,
        estimatedPrice: s.estimatedPrice, category: s.category, active: true
      }).pipe(tap(() => this.savedServiceNames.add(s.name))));
    if (!this.laborRateSaved && !!this.laborRate && this.laborRate > 0) {
      requests.push(this.garageService.addCatalogItem(id, {
        name: 'Main d\'œuvre (heure)',
        description: 'Taux horaire de main d\'œuvre',
        defaultPriceHt: this.laborRate,
        tvaRate: this.garage?.defaultTvaRate ?? 20,
        lineType: 'LABOR',
        active: true
      }).pipe(tap(() => this.laborRateSaved = true)));
    }
    return this.runAll(requests);
  }

  private saveSchedule(id: string): Observable<void> {
    const key = (r: { dayOfWeek: string; startTime: string; endTime: string }) =>
      `${r.dayOfWeek}|${r.startTime.slice(0, 5)}|${r.endTime.slice(0, 5)}`;
    const wanted = this.schedule
      .filter(d => d.active && !!d.startTime && !!d.endTime)
      .flatMap(d => this.openingRanges(d).map(r => ({ dayOfWeek: d.dayOfWeek, startTime: r.startTime, endTime: r.endTime })));
    const wantedKeys = new Set(wanted.map(key));
    const savedKeys = new Set(this.savedRanges.map(key));
    return this.runAll([
      ...this.savedRanges.filter(r => !wantedKeys.has(key(r))).map(r =>
        this.availabilityService.deleteAvailability(id, r.id).pipe(
          tap(() => this.savedRanges = this.savedRanges.filter(saved => saved.id !== r.id)))),
      ...wanted.filter(r => !savedKeys.has(key(r))).map(r =>
        this.availabilityService.createAvailability(id, { ...r, slotDurationMinutes: 30, maxConcurrentAppointments: 1 }).pipe(
          tap(created => this.savedRanges = [...this.savedRanges, created])))
    ]);
  }

  /** Attend toutes les réponses avant de signaler un échec : sans cela, on ne saurait pas ce qui est enregistré. */
  private runAll(requests: Observable<unknown>[]): Observable<void> {
    if (requests.length === 0) return of(undefined);
    return forkJoin(requests.map(r => r.pipe(map(() => true), catchError(() => of(false))))).pipe(
      switchMap(results => results.every(Boolean) ? of(undefined) : throwError(() => new Error('incomplete')))
    );
  }

  finish(target: FinishTarget = '/dashboard'): void {
    const id = this.garageId;
    if (!id) return;
    this.saving = true;
    this.garageService.completeOnboarding(id).subscribe({
      next: () => {
        this.saving = false;
        this.toastService.success('Votre atelier est prêt !');
        this.router.navigate([target]);
      },
      error: () => {
        // Ne pas naviguer : l'onboarding n'est pas enregistré comme terminé côté serveur, on
        // laisse l'utilisateur réessayer plutôt que de le lâcher dans une app non configurée.
        this.saving = false;
        this.toastService.error('Impossible de finaliser la configuration. Réessayez.');
      }
    });
  }

  copyUrl(): void {
    if (this.publicUrl) {
      navigator.clipboard.writeText(this.publicUrl);
      this.toastService.success('Lien copié dans le presse-papier !');
    }
  }

  applyTimeToAll(startTime: string, endTime: string): void {
    this.schedule.filter(d => d.active).forEach(d => { d.startTime = startTime; d.endTime = endTime; });
  }
}
