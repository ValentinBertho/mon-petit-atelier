import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { GarageService } from '../../core/services/garage.service';
import { AuthService } from '../../core/services/auth.service';
import { AvailabilityService } from '../../core/services/availability.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { Garage } from '../../core/models/garage.model';

interface ServicePreset {
  name: string;
  description: string;
  durationMinutes: number;
  estimatedPrice: number;
  selected: boolean;
}

interface DaySchedule {
  dayOfWeek: number;
  label: string;
  active: boolean;
  startTime: string;
  endTime: string;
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
  garageInfo = { name: '', siret: '', legalForm: '', phone: '', email: '', addressLine1: '', zipCode: '', city: '' };

  // Step 3 — Services
  servicePresets: ServicePreset[] = [
    { name: 'Vidange + filtre à huile', description: 'Vidange moteur et remplacement filtre à huile', durationMinutes: 60, estimatedPrice: 89, selected: false },
    { name: 'Révision complète', description: 'Contrôle et remplacement des consommables', durationMinutes: 90, estimatedPrice: 149, selected: false },
    { name: 'Freins (disques + plaquettes)', description: 'Remplacement disques et plaquettes d\'un essieu', durationMinutes: 90, estimatedPrice: 180, selected: false },
    { name: 'Changement pneumatiques', description: 'Montage et équilibrage 4 pneus', durationMinutes: 60, estimatedPrice: 60, selected: false },
    { name: 'Diagnostic électronique', description: 'Lecture et analyse des codes défauts', durationMinutes: 30, estimatedPrice: 55, selected: false },
    { name: 'Contrôle pré-CT', description: 'Vérification complète avant contrôle technique', durationMinutes: 60, estimatedPrice: 75, selected: false },
    { name: 'Distribution / courroie', description: 'Remplacement courroie de distribution', durationMinutes: 180, estimatedPrice: 350, selected: false },
    { name: 'Climatisation (recharge)', description: 'Recharge gaz et contrôle circuit clim', durationMinutes: 60, estimatedPrice: 95, selected: false },
  ];
  customService = { name: '', durationMinutes: 60, estimatedPrice: 0 };
  showCustomService = false;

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
        this.garageInfo = {
          name: g.name || '',
          siret: g.siret || '',
          legalForm: g.legalForm || '',
          phone: g.phone || '',
          email: g.email || '',
          addressLine1: g.addressLine1 || '',
          zipCode: g.zipCode || '',
          city: g.city || ''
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
    return this.schedule.some(d => d.active && !!d.startTime && !!d.endTime);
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
      next: (g) => { this.garage = g; this.saving = false; this.step++; },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la sauvegarde.'); }
    });
  }

  private saveServices(): void {
    const id = this.garageId;
    if (!id) return;
    const toCreate = this.selectedServices;
    if (toCreate.length === 0) { this.step++; return; }
    this.saving = true;
    const requests = toCreate.map(s =>
      this.garageService.addService(id, { name: s.name, description: s.description, durationMinutes: s.durationMinutes, estimatedPrice: s.estimatedPrice, active: true })
    );
    forkJoin(requests).subscribe({
      next: () => { this.saving = false; this.step++; },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la création des prestations.'); }
    });
  }

  private saveSchedule(): void {
    const id = this.garageId;
    if (!id) return;
    this.saving = true;
    const availabilities = this.schedule
      .filter(d => d.active)
      .map(d => ({ dayOfWeek: d.dayOfWeek, startTime: d.startTime, endTime: d.endTime, slotDurationMinutes: 30, active: true } as any));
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
