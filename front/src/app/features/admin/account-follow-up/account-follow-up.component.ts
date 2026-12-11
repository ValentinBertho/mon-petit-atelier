import { Component, Input, OnChanges, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import {
  AccountNote, AccountReminder, AccountScore, AccountTag, AccountTimeline, AdminAccountService,
  EmailTemplate, TemplateDraft, scoreLevel
} from '../../../core/services/admin-account.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface Block<T> {
  loading: boolean;
  error: boolean;
  data: T | null;
}

function emptyBlock<T>(): Block<T> {
  return { loading: true, error: false, data: null };
}

/**
 * Fiche de suivi d'un atelier par l'équipe : score, étiquettes, rappels, e-mail type, notes et
 * frise. Chaque bloc a son appel : un bloc en erreur le dit et propose de réessayer, il n'affiche
 * jamais un zéro ou une liste vide à la place.
 */
@Component({
  selector: 'app-account-follow-up',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './account-follow-up.component.html',
  styleUrl: './account-follow-up.component.scss'
})
export class AccountFollowUpComponent implements OnChanges {
  @Input({ required: true }) garageId = '';

  private api = inject(AdminAccountService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  score: Block<AccountScore> = emptyBlock();
  tags: Block<AccountTag[]> = emptyBlock();
  reminders: Block<AccountReminder[]> = emptyBlock();
  notes: Block<AccountNote[]> = emptyBlock();
  timeline: Block<AccountTimeline> = emptyBlock();
  templates: Block<EmailTemplate[]> = emptyBlock();

  allTags: AccountTag[] = [];
  tagInput = '';
  addingTag = false;

  reminderDate = this.inDays(7);
  reminderText = '';
  savingReminder = false;
  showDoneReminders = false;

  noteText = '';
  savingNote = false;

  selectedTemplate = '';
  draft: TemplateDraft | null = null;
  draftError = '';
  loadingDraft = false;
  sending = false;
  lastSentConversation: string | null = null;

  timelineLimit = 12;

  readonly scoreLevel = scoreLevel;

  ngOnChanges(): void {
    if (!this.garageId) return;
    this.loadScore();
    this.loadTags();
    this.loadReminders();
    this.loadNotes();
    this.loadTimeline();
    this.loadTemplates();
  }

  private load<T>(block: Block<T>, source: Observable<T>): void {
    block.loading = true;
    block.error = false;
    source.subscribe({
      next: data => { block.data = data; block.loading = false; },
      error: () => { block.error = true; block.loading = false; }
    });
  }

  loadScore(): void { this.load(this.score, this.api.score(this.garageId)); }
  loadTimeline(): void { this.load(this.timeline, this.api.timeline(this.garageId)); }
  loadNotes(): void { this.load(this.notes, this.api.notes(this.garageId)); }
  loadReminders(): void { this.load(this.reminders, this.api.reminders(this.garageId)); }
  loadTemplates(): void { this.load(this.templates, this.api.templates()); }

  loadTags(): void {
    this.load(this.tags, this.api.garageTags(this.garageId));
    this.api.allTags().subscribe({ next: t => this.allTags = t, error: () => this.allTags = [] });
  }

  // ── Étiquettes ──────────────────────────────────────────────────────────
  get tagSuggestions(): AccountTag[] {
    const mine = new Set((this.tags.data || []).map(t => t.id));
    const q = this.tagInput.trim().toLowerCase();
    return this.allTags.filter(t => !mine.has(t.id) && (!q || t.name.toLowerCase().includes(q))).slice(0, 6);
  }

  addTag(tag?: AccountTag): void {
    const name = this.tagInput.trim();
    if (!tag && !name) return;
    this.addingTag = true;
    this.api.addTag(this.garageId, tag ? { tagId: tag.id } : { name }).subscribe({
      next: list => {
        this.tags.data = list;
        this.tagInput = '';
        this.addingTag = false;
        this.api.allTags().subscribe({ next: t => this.allTags = t, error: () => {} });
      },
      error: err => { this.addingTag = false; this.toast.error(err?.error?.message || "Étiquette non ajoutée"); }
    });
  }

  removeTag(tag: AccountTag): void {
    this.api.removeTag(this.garageId, tag.id).subscribe({
      next: list => this.tags.data = list,
      error: () => this.toast.error("Étiquette non retirée")
    });
  }

  // ── Rappels ─────────────────────────────────────────────────────────────
  get openReminders(): AccountReminder[] {
    return (this.reminders.data || []).filter(r => !r.doneAt);
  }

  get doneReminders(): AccountReminder[] {
    return (this.reminders.data || []).filter(r => !!r.doneAt);
  }

  isDue(r: AccountReminder): boolean {
    return !r.doneAt && r.dueDate <= this.inDays(0);
  }

  addReminder(): void {
    if (!this.reminderDate || !this.reminderText.trim()) return;
    this.savingReminder = true;
    this.api.addReminder(this.garageId, this.reminderDate, this.reminderText.trim()).subscribe({
      next: () => {
        this.savingReminder = false;
        this.reminderText = '';
        this.reminderDate = this.inDays(7);
        this.toast.success('Rappel ajouté');
        this.loadReminders();
      },
      error: err => { this.savingReminder = false; this.toast.error(err?.error?.message || 'Rappel non enregistré'); }
    });
  }

  toggleReminder(r: AccountReminder): void {
    this.api.setReminderDone(this.garageId, r.id, !r.doneAt).subscribe({
      next: () => { this.toast.success(r.doneAt ? 'Rappel rouvert' : 'Rappel fait'); this.loadReminders(); this.loadTimeline(); },
      error: () => this.toast.error('Rappel non modifié')
    });
  }

  async deleteReminder(r: AccountReminder): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Supprimer ce rappel', message: `« ${r.text} »`, confirmLabel: 'Supprimer', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.api.deleteReminder(this.garageId, r.id).subscribe({
      next: () => { this.toast.success('Rappel supprimé'); this.loadReminders(); },
      error: () => this.toast.error('Rappel non supprimé')
    });
  }

  // ── Notes ───────────────────────────────────────────────────────────────
  addNote(): void {
    const body = this.noteText.trim();
    if (!body) return;
    this.savingNote = true;
    this.api.addNote(this.garageId, body).subscribe({
      next: note => {
        this.savingNote = false;
        this.noteText = '';
        this.notes.data = [note, ...(this.notes.data || [])];
        this.toast.success('Note enregistrée');
        this.loadTimeline();
      },
      error: err => { this.savingNote = false; this.toast.error(err?.error?.message || 'Note non enregistrée'); }
    });
  }

  async deleteNote(note: AccountNote): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Supprimer cette note', message: 'La note sera effacée définitivement.',
      confirmLabel: 'Supprimer', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.api.deleteNote(this.garageId, note.id).subscribe({
      next: () => { this.notes.data = (this.notes.data || []).filter(n => n.id !== note.id); this.toast.success('Note supprimée'); },
      error: () => this.toast.error('Note non supprimée')
    });
  }

  // ── E-mail type ─────────────────────────────────────────────────────────
  chooseTemplate(key: string): void {
    this.selectedTemplate = key;
    this.draft = null;
    this.draftError = '';
    this.lastSentConversation = null;
    if (!key) return;
    this.loadingDraft = true;
    this.api.preview(this.garageId, key).subscribe({
      next: d => { this.draft = d; this.loadingDraft = false; },
      error: err => { this.loadingDraft = false; this.draftError = err?.error?.message || 'Modèle indisponible'; }
    });
  }

  sendDraft(): void {
    if (!this.draft || !this.draft.subject.trim() || !this.draft.body.trim()) return;
    this.sending = true;
    this.api.sendTemplate(this.garageId, this.selectedTemplate, this.draft.subject, this.draft.body).subscribe({
      next: res => {
        this.sending = false;
        if (res.sent) {
          this.toast.success(`E-mail envoyé à ${res.to}`);
        } else {
          this.toast.error("E-mail non envoyé : il reste dans la messagerie, marqué « non envoyé »");
        }
        this.lastSentConversation = res.conversationId;
        this.draft = null;
        this.selectedTemplate = '';
        this.loadTimeline();
      },
      error: err => { this.sending = false; this.toast.error(err?.error?.message || "E-mail non envoyé"); }
    });
  }

  // ── Frise ───────────────────────────────────────────────────────────────
  get visibleEvents() {
    return (this.timeline.data?.events || []).slice(0, this.timelineLimit);
  }

  private inDays(days: number): string {
    const d = new Date();
    d.setDate(d.getDate() + days);
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
  }
}
