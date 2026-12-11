import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { NpsService } from '../../../core/services/nps.service';
import { ToastService } from '../toast/toast.service';

/** Délai avant de proposer la question : on ne l'affiche pas au moment où le gérant arrive. */
const ASK_DELAY_MS = 20_000;

/**
 * Carte « Recommanderiez-vous Mon Petit Atelier ? » proposée au gérant après 30 jours, puis tous
 * les 90 jours (le serveur décide). Jamais dans un atelier d'essai ni en « voir en tant que ».
 */
@Component({
  selector: 'app-nps-prompt',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './nps-prompt.component.html',
  styleUrl: './nps-prompt.component.scss'
})
export class NpsPromptComponent implements OnInit, OnDestroy {
  private auth = inject(AuthService);
  private nps = inject(NpsService);
  private toast = inject(ToastService);

  readonly scores = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10];
  visible = false;
  score: number | null = null;
  comment = '';
  sending = false;

  private checkedFor: string | null = null;
  private timer: ReturnType<typeof setTimeout> | null = null;
  private sub?: Subscription;

  ngOnInit(): void {
    this.sub = this.auth.currentUser$.subscribe(user => {
      const eligible = !!user && user.role === 'GARAGE_OWNER' && !user.demoExpiresAt && !user.impersonatedBy;
      if (!eligible) {
        this.clearTimer();
        this.visible = false;
        this.checkedFor = null;
        return;
      }
      const key = user.email ?? '';
      if (this.checkedFor === key) return;
      this.checkedFor = key;
      this.clearTimer();
      this.timer = setTimeout(() => this.check(), ASK_DELAY_MS);
    });
  }

  ngOnDestroy(): void {
    this.clearTimer();
    this.sub?.unsubscribe();
  }

  private clearTimer(): void {
    if (this.timer) clearTimeout(this.timer);
    this.timer = null;
  }

  private check(): void {
    this.nps.shouldAsk().subscribe({
      next: show => this.visible = show,
      error: () => this.visible = false
    });
  }

  select(score: number): void {
    this.score = score;
  }

  get commentPrompt(): string {
    if (this.score === null) return '';
    if (this.score >= 9) return 'Qu\'est-ce qui vous plaît le plus ?';
    if (this.score >= 7) return 'Qu\'est-ce qui vous ferait mettre 10 ?';
    return 'Qu\'est-ce qui vous gêne le plus ?';
  }

  send(): void {
    if (this.score === null || this.sending) return;
    this.sending = true;
    this.nps.answer(this.score, this.comment).subscribe({
      next: () => {
        this.sending = false;
        this.visible = false;
        this.toast.success('Merci pour votre avis !');
      },
      error: err => {
        this.sending = false;
        this.toast.error(err?.error?.message || 'Avis non envoyé, réessayez');
      }
    });
  }

  later(): void {
    this.visible = false;
    this.nps.dismiss().subscribe({ error: () => {} });
  }
}
