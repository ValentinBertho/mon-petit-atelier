import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { rememberedCampaign, rememberedTrial } from '../../core/signup-source';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { WorkshopRequestPayload, WorkshopRequestService } from '../../core/services/workshop-request.service';

@Component({
  selector: 'app-inscription',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './inscription.component.html',
  styleUrl: './inscription.component.scss'
})
export class InscriptionComponent implements OnInit {
  private authService = inject(AuthService);
  private toast = inject(ToastService);
  private router = inject(Router);
  private workshopRequestService = inject(WorkshopRequestService);

  private readonly openedAt = Date.now();

  form: WorkshopRequestPayload = {
    garageType: 'AUTO',
    workshopName: '',
    contactFirstName: '',
    contactLastName: '',
    email: '',
    phone: '',
    city: '',
    message: '',
    referral: '',
    referralOther: '',
    website: ''
  };

  readonly referralOptions = [
    { value: 'search', label: 'Recherche sur internet' },
    { value: 'social', label: 'Réseaux sociaux' },
    { value: 'word_of_mouth', label: 'Bouche-à-oreille, un autre atelier' },
    { value: 'supplier', label: 'Fournisseur ou distributeur' },
    { value: 'event', label: 'Salon ou événement' },
    { value: 'press', label: 'Article ou presse' },
    { value: 'other', label: 'Autre' }
  ];

  cgAccepted = false;
  dpaAccepted = false;
  loading = false;
  success = false;
  error = '';
  demoAvailable = false;
  demoLoading = false;

  private queryParams = inject(ActivatedRoute).snapshot.queryParamMap;

  ngOnInit(): void {
    // Depuis « Voyez votre garage en ligne », sur la page d'accueil.
    this.form.workshopName = this.queryParams.get('nom')?.slice(0, 60) ?? '';
    const type = this.queryParams.get('type');
    if (type === 'MOTO' || type === 'CYCLE') this.form.garageType = type;
    this.authService.isDemoAvailable().subscribe({
      next: available => this.demoAvailable = available,
      error: () => this.demoAvailable = false
    });
  }

  /** La demande est relue à la main : l'atelier d'essai permet de découvrir l'outil sans attendre. */
  startDemo(): void {
    if (this.demoLoading) return;
    this.demoLoading = true;
    this.authService.startDemo(this.form.garageType === 'CYCLE').subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: err => {
        this.demoLoading = false;
        this.toast.error(err?.error?.message || 'Impossible d\'ouvrir l\'atelier d\'essai. Réessayez dans un instant.');
      }
    });
  }

  submit(): void {
    if (!this.form.workshopName || !this.form.contactFirstName || !this.form.contactLastName || !this.form.email) {
      this.error = 'Merci de remplir tous les champs obligatoires.';
      return;
    }
    if (!this.cgAccepted) {
      this.error = 'Vous devez accepter les Conditions Générales d\'Utilisation pour continuer.';
      return;
    }
    if (!this.dpaAccepted) {
      this.error = 'Vous devez accepter l\'Accord de traitement des données (DPA) pour continuer.';
      return;
    }

    this.loading = true;
    this.error = '';

    this.workshopRequestService.create({
      ...this.form,
      referralOther: this.form.referral === 'other' ? this.form.referralOther : '',
      campaign: rememberedCampaign() ?? undefined,
      trialToken: rememberedTrial() ?? undefined,
      fillMs: String(Date.now() - this.openedAt)
    }).subscribe({
      next: () => {
        this.loading = false;
        this.success = true;
      },
      error: (err) => {
        this.loading = false;
        this.error = err?.status === 400 && err?.error?.error
          ? err.error.error + '.'
          : 'Impossible d\'envoyer la demande. Merci de réessayer ou de nous contacter par email.';
      }
    });
  }
}
