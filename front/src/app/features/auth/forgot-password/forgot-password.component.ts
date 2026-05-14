import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { BlueprintBgComponent } from '../../../shared/illustrations/blueprint-bg.component';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, BlueprintBgComponent],
  templateUrl: './forgot-password.component.html',
  styleUrl: './forgot-password.component.scss'
})
export class ForgotPasswordComponent {
  private authService = inject(AuthService);

  email = '';
  loading = false;
  error = '';
  success = false;

  sendResetLink(): void {
    if (!this.email) {
      this.error = 'Veuillez saisir votre adresse email';
      return;
    }

    this.loading = true;
    this.error = '';
    this.success = false;

    this.authService.forgotPassword(this.email).subscribe({
      next: () => {
        this.loading = false;
        this.success = true;
      },
      error: () => {
        this.loading = false;
        this.success = true; // Always show success for security
      }
    });
  }
}
