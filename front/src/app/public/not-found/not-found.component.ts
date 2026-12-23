import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

/** Adresse inconnue : on le dit, plutôt que de renvoyer sans explication vers la connexion. */
@Component({
  selector: 'app-not-found',
  standalone: true,
  imports: [RouterLink],
  template: `
    <main class="nf">
      <img src="assets/images/logo.png" alt="Mon Petit Atelier" class="nf__logo" width="48" height="48" />
      <p class="nf__code">Erreur 404</p>
      <h1 class="nf__title">Cette page n'existe pas</h1>
      <p class="nf__text">Le lien est peut-être incomplet, ou la page a été déplacée.</p>
      <a class="btn btn-primary" [routerLink]="loggedIn ? '/dashboard' : '/'">
        {{ loggedIn ? 'Retour au tableau de bord' : 'Retour à l\\'accueil' }}
      </a>
    </main>
  `,
  styles: [`
    .nf {
      min-height: 70dvh;
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      justify-content: center;
      gap: 12px;
      max-width: 520px;
      margin: 0 auto;
      padding: 32px 24px;
    }
    .nf__logo { border-radius: var(--radius-sm); margin-bottom: 12px; }
    .nf__code { margin: 0; font-size: 13px; color: var(--ink-3); }
    .nf__title {
      margin: 0;
      font-family: var(--font-display);
      font-size: 2.5rem;
      font-weight: 600;
      line-height: 1.1;
      letter-spacing: -0.02em;
      color: var(--ink);
    }
    .nf__text { margin: 0 0 12px; font-size: 16px; color: var(--ink-2); }
    @media (max-width: 480px) { .nf__title { font-size: 1.75rem; } }
  `]
})
export class NotFoundComponent {
  readonly loggedIn = inject(AuthService).isLoggedIn();
}
