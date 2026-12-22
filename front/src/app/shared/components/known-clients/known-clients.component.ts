import { Component, ElementRef, EventEmitter, Output, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import { ClientMatch, describeMatch } from '../../../core/models/counter-intake.model';

interface Criteria { name?: string; phone?: string; plate?: string }

/**
 * Garde-fou contre les fiches en double : à placer dans tout formulaire qui crée un client.
 * `verify` laisse passer si rien ne ressemble, sinon affiche les fiches connues et attend un choix.
 */
@Component({
  selector: 'app-known-clients',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './known-clients.component.html',
  styleUrl: './known-clients.component.scss',
})
export class KnownClientsComponent {
  /** L'atelier choisit la fiche déjà connue. */
  @Output() use = new EventEmitter<ClientMatch>();

  private authService = inject(AuthService);
  private clientService = inject(ClientService);

  private host = inject<ElementRef<HTMLElement>>(ElementRef);

  readonly describe = describeMatch;
  matches: ClientMatch[] = [];
  checking = false;
  private confirmedKey = '';
  private pending: { key: string; proceed: (confirmed: boolean) => void } | null = null;

  /**
   * @param proceed appelé quand la création peut se faire ; `confirmed` est vrai si l'atelier a vu une
   *                fiche ressemblante et dit que c'est une autre personne
   */
  verify(criteria: Criteria, selectedClientId: string | null, proceed: (confirmed: boolean) => void): void {
    if (this.checking) return;
    const garageId = this.authService.getGarageId();
    const key = JSON.stringify(criteria);
    if (key === this.confirmedKey) { proceed(true); return; }
    if (!garageId || !Object.values(criteria).some(value => value?.trim())) { proceed(false); return; }

    this.matches = [];
    this.checking = true;
    this.clientService.findKnownClients(garageId, criteria).subscribe({
      next: matches => {
        this.checking = false;
        this.matches = matches.filter(match => match.clientId !== selectedClientId);
        if (this.matches.length === 0) proceed(false);
        else {
          this.pending = { key, proceed };
          // Sur téléphone, la question peut tomber sous les boutons ou hors de l'écran.
          setTimeout(() => this.host.nativeElement.scrollIntoView({ block: 'center', behavior: 'smooth' }));
        }
      },
      error: () => { this.checking = false; proceed(false); },
    });
  }

  clear(): void {
    this.matches = [];
    this.pending = null;
  }

  choose(match: ClientMatch): void {
    this.clear();
    this.use.emit(match);
  }

  createAnyway(): void {
    const pending = this.pending;
    this.clear();
    if (!pending) return;
    this.confirmedKey = pending.key;
    pending.proceed(true);
  }
}
