import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { WorkshopRequestService } from '../../core/services/workshop-request.service';

@Component({
  selector: 'app-request-workshop',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './request-workshop.component.html',
  styleUrl: './request-workshop.component.scss'
})
export class RequestWorkshopComponent {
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

  loading = false;
  success = '';
  error = '';

  submit(): void {
    if (!this.form.workshopName || !this.form.contactFirstName || !this.form.contactLastName || !this.form.email) {
      this.error = 'Merci de remplir les champs obligatoires.';
      return;
    }

    this.loading = true;
    this.success = '';
    this.error = '';

    this.workshopRequestService.create(this.form).subscribe({
      next: () => {
        this.loading = false;
        this.success = 'Demande envoyée ✅ Nous revenons vers vous sous 24 à 48h.';
        this.form = {
          workshopName: '',
          contactFirstName: '',
          contactLastName: '',
          email: '',
          phone: '',
          city: '',
          message: ''
        };
      },
      error: () => {
        this.loading = false;
        this.error = 'Impossible d\'envoyer la demande. Merci de réessayer.';
      }
    });
  }
}
