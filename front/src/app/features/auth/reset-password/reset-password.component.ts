import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './reset-password.component.html',
  styleUrl: './reset-password.component.scss'
})
export class ResetPasswordComponent implements OnInit {
  private authService = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  token = '';
  newPassword = '';
  confirmPassword = '';
  loading = false;
  error = '';
  success = false;
  validatingToken = true;
  tokenValid = false;
  userFirstName = '';

  ngOnInit(): void {
    this.token = (this.route.snapshot.queryParams['token'] || '').trim();
    if (this.token) {
      this.validateToken();
    } else {
      this.validatingToken = false;
      this.error = 'Token manquant';
    }
  }

  validateToken(): void {
    this.authService.validateToken(this.token).subscribe({
      next: (response: any) => {
        this.validatingToken = false;
        this.tokenValid = response.valid;
        this.userFirstName = response.userFirstName || '';
        if (!response.valid) {
          this.error = response.message || 'Token invalide ou expiré';
        }
      },
      error: () => {
        this.validatingToken = false;
        this.tokenValid = false;
        this.error = 'Erreur lors de la validation du token';
      }
    });
  }

  resetPassword(): void {
    if (!this.newPassword || !this.confirmPassword) {
      this.error = 'Veuillez remplir tous les champs';
      return;
    }

    if (this.newPassword.length < 8) {
      this.error = 'Le mot de passe doit contenir au moins 8 caractères';
      return;
    }

    if (this.newPassword !== this.confirmPassword) {
      this.error = 'Les mots de passe ne correspondent pas';
      return;
    }

    this.loading = true;
    this.error = '';

    this.authService.resetPassword(this.token, this.newPassword).subscribe({
      next: () => {
        this.loading = false;
        this.success = true;
        setTimeout(() => {
          this.router.navigate(['/login']);
        }, 3000);
      },
      error: (err) => {
        this.loading = false;
        this.error = err.error?.message || 'Erreur lors de la réinitialisation du mot de passe';
      }
    });
  }
}
