import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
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
      next: () => this.redirectByRole(),
      error: (err) => {
        this.loading = false;
        this.error = err.status === 401 ? 'Email ou mot de passe incorrect' : 'Erreur de connexion. Veuillez reessayer.';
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
