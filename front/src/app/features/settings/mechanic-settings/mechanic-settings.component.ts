import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-mechanic-settings',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './mechanic-settings.component.html',
  styleUrl: './mechanic-settings.component.scss'
})
export class MechanicSettingsComponent implements OnInit {
  @Input() embedded = false;

  private mechanicService = inject(MechanicService);
  private authService = inject(AuthService);
  private fb = inject(FormBuilder);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  mechanics: any[] = [];
  loading = true;
  showForm = false;
  saving = false;
  error = '';

  form!: FormGroup;

  ngOnInit(): void {
    this.form = this.fb.group({
      firstName: ['', Validators.required],
      lastName: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      phone: ['']
    });
    this.loadMechanics();
  }

  loadMechanics(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    this.mechanicService.getMechanics(garageId).subscribe({
      next: (data) => {
        this.mechanics = data;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  toggleForm(): void {
    this.showForm = !this.showForm;
    if (this.showForm) {
      this.form.reset();
      this.error = '';
    }
  }

  addMechanic(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.saving = true;
    this.error = '';
    this.mechanicService.addMechanic(garageId, this.form.value).subscribe({
      next: () => {
        this.showForm = false;
        this.saving = false;
        this.toastService.success('Mécanicien ajouté. Un email lui a été envoyé pour créer son mot de passe.');
        this.loadMechanics();
      },
      error: (err: any) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de l\'ajout.';
        this.toastService.error(err.error?.message || 'Erreur lors de l\'ajout.');
      }
    });
  }

  toggleStatus(mechanic: any): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.mechanicService.toggleMechanicStatus(garageId, mechanic.id).subscribe({
      next: (updated) => {
        const idx = this.mechanics.findIndex(m => m.id === updated.id);
        if (idx !== -1) this.mechanics[idx] = updated;
        this.toastService.success('Statut mis à jour.');
      }
    });
  }

  async deleteMechanic(mechanic: any): Promise<void> {
    if (!await this.confirmService.confirm(`Supprimer le mecanicien ${mechanic.firstName} ${mechanic.lastName} ?`)) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.mechanicService.deleteMechanic(garageId, mechanic.id).subscribe({
      next: () => {
        this.mechanics = this.mechanics.filter(m => m.id !== mechanic.id);
        this.toastService.success('Mécanicien supprimé.');
      }
    });
  }
}
