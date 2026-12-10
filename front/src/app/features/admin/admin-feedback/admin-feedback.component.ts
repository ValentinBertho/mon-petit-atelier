import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminAccountService, FeedbackStatus, UserFeedbackItem } from '../../../core/services/admin-account.service';
import { ToastService } from '../../../shared/components/toast/toast.service';

/** Retours envoyés depuis l'application : lire, répondre par la messagerie, classer. */
@Component({
  selector: 'app-admin-feedback',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-feedback.component.html',
  styleUrl: './admin-feedback.component.scss'
})
export class AdminFeedbackComponent implements OnInit {
  private api = inject(AdminAccountService);
  private toast = inject(ToastService);

  filter: 'NEW' | 'IN_PROGRESS' | 'DONE' | 'all' = 'NEW';
  loading = true;
  error = false;
  items: UserFeedbackItem[] = [];

  openId: string | null = null;
  replyText = '';
  replying = false;

  readonly filters: { value: AdminFeedbackComponent['filter']; label: string }[] = [
    { value: 'NEW', label: 'Nouveaux' },
    { value: 'IN_PROGRESS', label: 'En cours' },
    { value: 'DONE', label: 'Traités' },
    { value: 'all', label: 'Tous' }
  ];
  readonly statusLabels: Record<FeedbackStatus, string> = { NEW: 'Nouveau', IN_PROGRESS: 'En cours', DONE: 'Traité' };
  readonly roleLabels: Record<string, string> = { GARAGE_OWNER: 'Gérant', MECHANIC: 'Mécanicien', CLIENT: 'Client', ADMIN: 'Admin' };

  ngOnInit(): void {
    this.load();
  }

  setFilter(f: AdminFeedbackComponent['filter']): void {
    this.filter = f;
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = false;
    this.api.feedback(this.filter).subscribe({
      next: list => { this.items = list; this.loading = false; },
      error: () => { this.error = true; this.loading = false; }
    });
  }

  toggle(item: UserFeedbackItem): void {
    this.openId = this.openId === item.id ? null : item.id;
    this.replyText = '';
  }

  setStatus(item: UserFeedbackItem, status: FeedbackStatus): void {
    this.api.setFeedbackStatus(item.id, status).subscribe({
      next: () => {
        this.toast.success(status === 'DONE' ? 'Retour classé « traité »' : 'Statut mis à jour');
        item.status = status;
        if (this.filter !== 'all' && this.filter !== status) {
          this.items = this.items.filter(i => i.id !== item.id);
        }
      },
      error: () => this.toast.error('Statut non modifié')
    });
  }

  reply(item: UserFeedbackItem): void {
    const body = this.replyText.trim();
    if (!body) return;
    this.replying = true;
    this.api.replyFeedback(item.id, body).subscribe({
      next: res => {
        this.replying = false;
        this.replyText = '';
        item.conversationId = res.conversationId;
        if (item.status === 'NEW') item.status = 'IN_PROGRESS';
        this.toast.success('Réponse envoyée depuis la messagerie');
      },
      error: err => { this.replying = false; this.toast.error(err?.error?.message || 'Réponse non envoyée'); }
    });
  }
}
