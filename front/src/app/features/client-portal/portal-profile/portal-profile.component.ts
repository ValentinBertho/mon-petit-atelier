import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-profile',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './portal-profile.component.html',
  styleUrl: './portal-profile.component.scss'
})
export class PortalProfileComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  profile: any = null;
  loading = true;
  editing = false;
  saving = false;
  changingPassword = false;
  savingPassword = false;

  editData = { phone: '', addressLine1: '', zipCode: '', city: '' };
  passwordData = { currentPassword: '', newPassword: '', confirmPassword: '' };
  passwordError = '';
  passwordSuccess = '';

  ngOnInit(): void {
    this.portalService.getProfile().subscribe({
      next: (p) => {
        this.profile = p;
        this.editData = {
          phone: p.phone || '',
          addressLine1: p.addressLine1 || '',
          zipCode: p.zipCode || '',
          city: p.city || ''
        };
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  startEdit(): void { this.editing = true; }
  cancelEdit(): void { this.editing = false; }

  saveProfile(): void {
    this.saving = true;
    this.portalService.updateProfile(this.editData).subscribe({
      next: (p) => {
        this.profile = p;
        this.editing = false;
        this.saving = false;
      },
      error: () => { this.saving = false; }
    });
  }

  startPasswordChange(): void {
    this.changingPassword = true;
    this.passwordError = '';
    this.passwordSuccess = '';
    this.passwordData = { currentPassword: '', newPassword: '', confirmPassword: '' };
  }

  cancelPasswordChange(): void {
    this.changingPassword = false;
    this.passwordError = '';
    this.passwordSuccess = '';
  }

  changePassword(): void {
    this.passwordError = '';
    this.passwordSuccess = '';

    // Validation
    if (!this.passwordData.currentPassword || !this.passwordData.newPassword || !this.passwordData.confirmPassword) {
      this.passwordError = 'Tous les champs sont requis';
      return;
    }

    if (this.passwordData.newPassword.length < 6) {
      this.passwordError = 'Le nouveau mot de passe doit contenir au moins 6 caractères';
      return;
    }

    if (this.passwordData.newPassword !== this.passwordData.confirmPassword) {
      this.passwordError = 'Les mots de passe ne correspondent pas';
      return;
    }

    this.savingPassword = true;
    this.portalService.changePassword(this.passwordData.currentPassword, this.passwordData.newPassword).subscribe({
      next: () => {
        this.passwordSuccess = 'Mot de passe modifié avec succès';
        this.savingPassword = false;
        setTimeout(() => {
          this.cancelPasswordChange();
        }, 2000);
      },
      error: (err) => {
        this.passwordError = err.error?.error || 'Erreur lors de la modification du mot de passe';
        this.savingPassword = false;
      }
    });
  }
}
