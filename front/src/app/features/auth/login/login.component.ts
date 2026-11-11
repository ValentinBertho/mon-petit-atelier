import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { AuthResponse, MfaSetupResponse } from '../../../core/models/user.model';
import { BlueprintBgComponent } from '../../../shared/illustrations/blueprint-bg.component';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BlueprintBgComponent],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss'
})
export class LoginComponent implements OnInit {
  private authService = inject(AuthService);
  private router = inject(Router);

  email = '';
  password = '';
  loading = false;
  error = '';

  /** Comptes ADMIN : deuxième étape, le code de l'application d'authentification. */
  step: 'password' | 'mfa' = 'password';
  mfaToken = '';
  mfaSetup: MfaSetupResponse | null = null;
  mfaCode = '';

  ngOnInit(): void {
    // If already authenticated (e.g. PWA restart), skip the login screen
    if (this.authService.isLoggedIn()) {
      this.redirectByRole();
    }
  }

  login(): void {
    if (!this.email || !this.password) {
      this.error = 'Veuillez remplir tous les champs';
      return;
    }
    this.loading = true;
    this.error = '';
    this.authService.login({ email: this.email, password: this.password }).subscribe({
      next: (response) => response.mfaRequired ? this.startMfa(response) : this.redirectByRole(),
      error: (err) => {
        this.loading = false;
        if (err.status === 401) {
          this.error = 'Email ou mot de passe incorrect';
        } else if (err.status === 429) {
          this.error = err.error?.message || 'Trop de tentatives de connexion. Réessayez dans quelques minutes.';
        } else {
          this.error = 'Erreur de connexion. Veuillez réessayer.';
        }
      }
    });
  }

  verifyMfa(): void {
    const code = this.mfaCode.replace(/\s/g, '');
    if (!/^\d{6}$/.test(code)) {
      this.error = 'Saisissez les 6 chiffres affichés par votre application';
      return;
    }
    this.loading = true;
    this.error = '';
    this.authService.verifyMfa(this.mfaToken, code).subscribe({
      next: () => this.redirectByRole(),
      error: (err) => {
        this.loading = false;
        this.mfaCode = '';
        if (err.status === 429) {
          this.error = err.error?.message || 'Trop de tentatives. Réessayez dans quelques minutes.';
        } else if (err.status === 401) {
          this.error = 'Code incorrect ou expiré. Si l\'erreur persiste, reprenez la connexion.';
        } else {
          this.error = 'Vérification impossible. Veuillez réessayer.';
        }
      }
    });
  }

  backToPassword(): void {
    this.step = 'password';
    this.mfaToken = '';
    this.mfaSetup = null;
    this.mfaCode = '';
    this.password = '';
    this.error = '';
  }

  private startMfa(response: AuthResponse): void {
    this.mfaToken = response.mfaToken ?? '';
    this.mfaCode = '';
    if (!response.mfaSetupRequired) {
      this.loading = false;
      this.step = 'mfa';
      return;
    }
    this.authService.setupMfa(this.mfaToken).subscribe({
      next: (setup) => {
        this.loading = false;
        this.mfaSetup = setup;
        this.step = 'mfa';
      },
      error: () => {
        this.loading = false;
        this.error = 'Impossible de préparer la double authentification. Veuillez réessayer.';
      }
    });
  }

  private redirectByRole(): void {
    const user = this.authService.getCurrentUser();
    if (user?.role === 'CLIENT') {
      this.router.navigate(['/mon-espace']);
    } else if (user?.role === 'ADMIN') {
      this.router.navigate(['/admin/dashboard']);
    } else {
      this.router.navigate(['/dashboard']);
    }
  }
}
