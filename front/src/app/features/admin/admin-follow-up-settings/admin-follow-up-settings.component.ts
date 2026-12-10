import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { AccountTag, AdminAccountService, EmailTemplate, TAG_COLORS } from '../../../core/services/admin-account.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface Block<T> { loading: boolean; error: boolean; data: T | null; }

/** Réglages du suivi : modèles d'e-mails et liste des étiquettes. */
@Component({
  selector: 'app-admin-follow-up-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './admin-follow-up-settings.component.html',
  styleUrl: './admin-follow-up-settings.component.scss'
})
export class AdminFollowUpSettingsComponent implements OnInit {
  private api = inject(AdminAccountService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  templates: Block<EmailTemplate[]> = { loading: true, error: false, data: null };
  tags: Block<AccountTag[]> = { loading: true, error: false, data: null };

  editing: EmailTemplate | null = null;
  savingTemplate = false;

  newTagName = '';
  newTagColor = 'grey';
  readonly colors = TAG_COLORS;
  readonly colorLabels: Record<string, string> = {
    grey: 'Gris', orange: 'Orange', green: 'Vert', blue: 'Bleu', red: 'Rouge', purple: 'Violet'
  };
  readonly fields = ['{prenom}', '{atelier}', '{ville}', '{lien}'];

  ngOnInit(): void {
    this.loadTemplates();
    this.loadTags();
  }

  private load<T>(block: Block<T>, source: Observable<T>): void {
    block.loading = true;
    block.error = false;
    source.subscribe({
      next: d => { block.data = d; block.loading = false; },
      error: () => { block.error = true; block.loading = false; }
    });
  }

  loadTemplates(): void { this.load(this.templates, this.api.templates()); }
  loadTags(): void { this.load(this.tags, this.api.allTags()); }

  edit(t: EmailTemplate): void {
    this.editing = { ...t };
  }

  saveTemplate(): void {
    if (!this.editing) return;
    const t = this.editing;
    if (!t.name.trim() || !t.subject.trim() || !t.body.trim()) return;
    this.savingTemplate = true;
    this.api.updateTemplate(t.id, { name: t.name, subject: t.subject, body: t.body }).subscribe({
      next: saved => {
        this.savingTemplate = false;
        this.templates.data = (this.templates.data || []).map(x => x.id === saved.id ? saved : x);
        this.editing = null;
        this.toast.success('Modèle enregistré');
      },
      error: err => { this.savingTemplate = false; this.toast.error(err?.error?.message || 'Modèle non enregistré'); }
    });
  }

  createTag(): void {
    const name = this.newTagName.trim();
    if (!name) return;
    this.api.createTag(name, this.newTagColor).subscribe({
      next: () => { this.newTagName = ''; this.toast.success('Étiquette créée'); this.loadTags(); },
      error: err => this.toast.error(err?.error?.message || 'Étiquette non créée')
    });
  }

  setColor(tag: AccountTag, color: string): void {
    this.api.updateTag(tag.id, { color }).subscribe({
      next: saved => tag.color = saved.color,
      error: () => this.toast.error('Couleur non enregistrée')
    });
  }

  rename(tag: AccountTag, name: string): void {
    const clean = name.trim();
    if (!clean || clean === tag.name) return;
    this.api.updateTag(tag.id, { name: clean }).subscribe({
      next: saved => { tag.name = saved.name; this.toast.success('Étiquette renommée'); },
      error: err => this.toast.error(err?.error?.message || 'Étiquette non renommée')
    });
  }

  async deleteTag(tag: AccountTag): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Supprimer cette étiquette',
      message: `« ${tag.name} » sera retirée de ${tag.garageCount || 0} atelier(s).`,
      confirmLabel: 'Supprimer', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.api.deleteTag(tag.id).subscribe({
      next: () => { this.toast.success('Étiquette supprimée'); this.loadTags(); },
      error: () => this.toast.error('Étiquette non supprimée')
    });
  }
}
