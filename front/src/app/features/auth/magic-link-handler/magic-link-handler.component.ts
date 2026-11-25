import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { environment } from '../../../../environments/environment';

/**
 * Ouvre l'espace client depuis un lien reçu par e-mail. Sert aussi la page « Recevoir un lien »
 * (`/acces-client`) : un client dont le lien a expiré ou a déjà servi en redemande un sans mot de passe.
 */
@Component({
  selector: 'app-magic-link-handler',
  standalone: true,
  imports: [FormsModule, RouterLink],
  templateUrl: './magic-link-handler.component.html',
  styleUrls: ['./magic-link-handler.component.scss'],
})
export class MagicLinkHandlerComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private http = inject(HttpClient);
  private authService = inject(AuthService);
  private toast = inject(ToastService);

  status: 'loading' | 'error' | 'expired' | 'request' = 'loading';
  email = '';
  sending = false;
  sent = false;

  ngOnInit(): void {
    if (this.route.snapshot.data['request']) {
      this.status = 'request';
      return;
    }

    const token = this.route.snapshot.queryParamMap.get('token');
    if (!token) {
      this.status = 'error';
      return;
    }

    this.authService.loginWithMagicLink(token).subscribe({
      next: (response) => {
        const redirectUrl = response.redirectUrl ?? '/mon-espace';
        this.router.navigateByUrl(redirectUrl);
      },
      error: (err) => {
        // Lien déjà utilisé mais session encore ouverte : on ouvre l'espace client directement.
        if (this.authService.isLoggedIn() && this.authService.getCurrentUser()?.role === 'CLIENT') {
          this.router.navigateByUrl('/mon-espace');
          return;
        }
        this.status = err.status === 410 ? 'expired' : 'error';
      },
    });
  }

  requestLink(): void {
    const email = this.email.trim();
    if (!email) return;
    this.sending = true;
    this.http.post<void>(`${environment.apiUrl}/public/client-access`, { email }).subscribe({
      next: () => {
        this.sending = false;
        this.sent = true;
      },
      error: (err) => {
        this.sending = false;
        this.toast.error(err?.status === 400
          ? 'Adresse e-mail invalide.'
          : 'L\'envoi n\'a pas abouti. Réessayez dans un instant.');
      },
    });
  }
}
