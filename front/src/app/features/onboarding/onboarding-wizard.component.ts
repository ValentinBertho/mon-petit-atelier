import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable, forkJoin } from 'rxjs';
import { GarageService } from '../../core/services/garage.service';
import { AuthService } from '../../core/services/auth.service';
import { AvailabilityService } from '../../core/services/availability.service';
import { ToastService } from '../../shared/components/toast/toast.service';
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
  dayOfWeek: number;
  label: string;
  active: boolean;
  startTime: string;
  endTime: string;
}

interface TimeRange { startTime: string; endTime: string; }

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
  /** Taux horaire HT ajouté au catalogue (ligne « Main d'œuvre »). Vide = rien d'ajouté. */
  laborRate: number | null = defaultLaborRateFor(null);
  private laborRateSaved = false;
  /** Prestations déjà créées : revenir à l'étape puis repartir ne les recrée pas. */
  private savedServiceNames = new Set<string>();

  // Step 4 — Schedule
  schedule: DaySchedule[] = [
    { dayOfWeek: 1, label: 'Lundi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 2, label: 'Mardi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 3, label: 'Mercredi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 4, label: 'Jeudi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 5, label: 'Vendredi', active: true, startTime: '08:00', endTime: '18:00' },
    { dayOfWeek: 6, label: 'Samedi', active: false, startTime: '08:00', endTime: '12:00' },
    { dayOfWeek: 0, label: 'Dimanche', active: false, startTime: '08:00', endTime: '12:00' },
  ];
  /** Pause de midi : aucun rendez-vous en ligne pendant ce temps. */
  lunchBreak = { enabled: true, startTime: '12:00', endTime: '14:00' };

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
    this.garageService.getGarage(id).subscribe({
      next: (g) => {
        this.garage = g;
        if (g.onboardingCompleted) { this.router.navigate(['/dashboard']); return; }
        this.servicePresets = this.presetsFor(g.garageType);
        this.laborRate = defaultLaborRateFor(g.garageType);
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
      },
      error: () => this.router.navigate(['/dashboard'])
    });
  }

  next(): void {
    if (this.step === 2) {
      if (!this.step2Valid) {
        this.toastService.error('Le nom de l\'atelier et le SIRET sont nécessaires pour émettre des factures.');
        return;
      }
      this.saveGarageInfo();
      return;
    }
    if (this.step === 4 && !this.step4Valid) {
      this.toastService.error('Indiquez au moins un jour d\'ouverture, sinon aucun créneau ne sera réservable.');
      return;
    }
    if (this.step === 3) { this.saveServices(); return; }
    if (this.step === 4) { this.saveSchedule(); return; }
    if (this.step < this.totalSteps) this.step++;
  }

  prev(): void { if (this.step > 1) this.step--; }

  /**
   * Étape 2 : le SIRET conditionne la facturation, le nom identifie l'atelier. Non esquivables —
   * sans eux la première facture ne peut pas être finalisée, et l'atelier ne le découvrirait qu'au
   * comptoir, client devant lui.
   */
  get step2Valid(): boolean {
    return !!this.garageInfo.name?.trim() && !!this.garageInfo.siret?.trim();
  }

  /** Étape 4 : au moins un jour d'ouverture, sinon aucun créneau réservable. */
  get step4Valid(): boolean {
    const lunchOk = !this.lunchBreak.enabled
      || (!!this.lunchBreak.startTime && !!this.lunchBreak.endTime && this.lunchBreak.startTime < this.lunchBreak.endTime);
    return lunchOk && this.schedule.some(d => d.active && !!d.startTime && !!d.endTime);
  }

  openingRanges(day: DaySchedule): TimeRange[] {
    return splitForLunchBreak(day, this.lunchBreak.enabled ? this.lunchBreak : null);
  }

  private saveGarageInfo(): void {
    const id = this.garageId;
    if (!id || !this.garage) return;
    this.saving = true;
    this.garageService.updateGarage(id, {
      ...this.garage,
      ...this.garageInfo,
      allowedTvaRates: this.garage.allowedTvaRates
    }).subscribe({
      next: (g) => {
        if (g.garageType !== this.garage?.garageType) {
          this.servicePresets = this.presetsFor(g.garageType);
          this.laborRate = defaultLaborRateFor(g.garageType);
        }
        this.garage = g;
        this.authService.updateGarageType(g.garageType);
        this.saving = false;
        this.step++;
      },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la sauvegarde.'); }
    });
  }

  private saveServices(): void {
    const id = this.garageId;
    if (!id) return;
    const toCreate = this.selectedServices.filter(s => !this.savedServiceNames.has(s.name));
    const requests: Observable<unknown>[] = toCreate.map(s =>
      this.garageService.addService(id, { name: s.name, description: s.description, durationMinutes: s.durationMinutes, estimatedPrice: s.estimatedPrice, category: s.category, active: true })
    );
    const addLabor = !this.laborRateSaved && !!this.laborRate && this.laborRate > 0;
    if (addLabor) {
      requests.push(this.garageService.addCatalogItem(id, {
        name: 'Main d\'œuvre (heure)',
        description: 'Taux horaire de main d\'œuvre',
        defaultPriceHt: this.laborRate!,
        tvaRate: this.garage?.defaultTvaRate ?? 20,
        lineType: 'LABOR',
        active: true
      }));
    }
    if (requests.length === 0) { this.step++; return; }
    this.saving = true;
    forkJoin(requests).subscribe({
      next: () => {
        // Revenir à cette étape puis repartir ne doit pas ajouter une seconde ligne de main d'œuvre.
        if (addLabor) this.laborRateSaved = true;
        toCreate.forEach(s => this.savedServiceNames.add(s.name));
        this.saving = false;
        this.step++;
      },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la création des prestations.'); }
    });
  }

  private saveSchedule(): void {
    const id = this.garageId;
    if (!id) return;
    this.saving = true;
    const availabilities = this.schedule
      .filter(d => d.active)
      .flatMap(d => this.openingRanges(d).map(r =>
        ({ dayOfWeek: d.dayOfWeek, startTime: r.startTime, endTime: r.endTime, slotDurationMinutes: 30, active: true } as any)));
    this.availabilityService.saveAvailabilities(id, availabilities).subscribe({
      next: () => { this.saving = false; this.step++; },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la sauvegarde des horaires.'); }
    });
  }

  finish(): void {
    const id = this.garageId;
    if (!id) return;
    this.saving = true;
    this.garageService.completeOnboarding(id).subscribe({
      next: () => {
        this.saving = false;
        this.toastService.success('Votre atelier est prêt !');
        this.router.navigate(['/dashboard']);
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
