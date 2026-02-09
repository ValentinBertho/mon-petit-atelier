import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-client-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './client-form.component.html',
  styleUrl: './client-form.component.scss'
})
export class ClientFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private clientService = inject(ClientService);
  private authService = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  form!: FormGroup;
  isEdit = false;
  clientId = '';
  loading = false;
  saving = false;
  error = '';

  ngOnInit(): void {
    this.form = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName: ['', [Validators.required, Validators.minLength(2)]],
      email: ['', [Validators.email]],
      phone: ['', [Validators.pattern(/^[0-9+\s()-]{6,20}$/)]],
      addressLine1: [''],
      zipCode: ['', [Validators.pattern(/^[0-9]{5}$/)]],
      city: [''],
      notes: [''],
      consentGiven: [true]
    });

    this.clientId = this.route.snapshot.paramMap.get('id') || '';
    if (this.clientId) {
      this.isEdit = true;
      this.loadClient();
    }
  }

  private loadClient(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.clientService.getClient(garageId, this.clientId).subscribe({
      next: (client) => {
        this.form.patchValue(client);
        this.loading = false;
      },
      error: () => {
        this.error = 'Impossible de charger les donnees du client.';
        this.loading = false;
      }
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';
    const data = this.form.value;

    const obs = this.isEdit
      ? this.clientService.updateClient(garageId, this.clientId, data)
      : this.clientService.createClient(garageId, data);

    obs.subscribe({
      next: (client) => {
        this.router.navigate(['/clients', client.id]);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue lors de l\'enregistrement.';
      }
    });
  }

  hasError(field: string): boolean {
    const control = this.form.get(field);
    return !!(control && control.invalid && control.touched);
  }

  getError(field: string): string {
    const control = this.form.get(field);
    if (!control || !control.errors) return '';

    if (control.errors['required']) return 'Ce champ est requis.';
    if (control.errors['minlength']) return `Minimum ${control.errors['minlength'].requiredLength} caracteres.`;
    if (control.errors['email']) return 'Adresse email invalide.';
    if (control.errors['pattern']) {
      if (field === 'phone') return 'Numero de telephone invalide.';
      if (field === 'zipCode') return 'Code postal invalide (5 chiffres).';
    }
    return 'Valeur invalide.';
  }
}
