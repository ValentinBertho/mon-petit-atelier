import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { WorkshopRequestService } from '../../core/services/workshop-request.service';

@Component({
  selector: 'app-inscription',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './inscription.component.html',
  styleUrl: './inscription.component.scss'
})
export class InscriptionComponent {
  private workshopRequestService = inject(WorkshopRequestService);

  form = {
    workshopName: '',
    contactFirstName: '',
    contactLastName: '',
    email: '',
    phone: '',
    city: '',
    message: ''
  };

  cgAccepted = false;
  dpaAccepted = false;
  loading = false;
  success = false;
  error = '';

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

    this.workshopRequestService.create(this.form).subscribe({
      next: () => {
        this.loading = false;
        this.success = true;
      },
      error: () => {
        this.loading = false;
        this.error = 'Impossible d\'envoyer la demande. Merci de réessayer ou de nous contacter par email.';
      }
    });
  }
}
