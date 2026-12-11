import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminGrowthService, AlertSettings, FollowUpRule, FollowUpSend } from '../../../core/services/admin-growth.service';
import { AccountTag, AdminAccountService, EmailTemplate, TAG_COLORS } from '../../../core/services/admin-account.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

interface Block<T> { loading: boolean; error: boolean; data: T | null; }

/** Réglages du suivi : relances automatiques, alerte d'incident, modèles d'e-mails et étiquettes. */
@Component({
  selector: 'app-admin-follow-up-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-follow-up-settings.component.html',
  styleUrl: './admin-follow-up-settings.component.scss'
})
export class AdminFollowUpSettingsComponent implements OnInit {
  private api = inject(AdminAccountService);
  private growth = inject(AdminGrowthService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);

  templates: Block<EmailTemplate[]> = { loading: true, error: false, data: null };
  tags: Block<AccountTag[]> = { loading: true, error: false, data: null };
  rules: Block<FollowUpRule[]> = { loading: true, error: false, data: null };
  sends: Block<FollowUpSend[]> = { loading: true, error: false, data: null };
  alert: Block<AlertSettings> = { loading: true, error: false, data: null };

  savingRule: string | null = null;
  alertEnabled = true;
  alertThreshold = 10;
  savingAlert = false;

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
    this.loadRules();
    this.loadSends();
    this.loadAlert();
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
  loadRules(): void { this.load(this.rules, this.growth.followUpRules()); }
  loadSends(): void { this.load(this.sends, this.growth.followUpSends()); }

  loadAlert(): void {
    this.alert.loading = true;
    this.alert.error = false;
    this.growth.alertSettings().subscribe({
      next: a => { this.applyAlert(a); this.alert.loading = false; },
      error: () => { this.alert.error = true; this.alert.loading = false; }
    });
  }

  // ── Relances automatiques ──
  toggleRule(rule: FollowUpRule, enabled: boolean): void {
    this.updateRule(rule, { enabled }, enabled ? 'Relance activée' : 'Relance coupée');
  }

  setRuleTemplate(rule: FollowUpRule, templateKey: string): void {
    if (templateKey === rule.templateKey) return;
    this.updateRule(rule, { templateKey }, 'Modèle de la relance changé');
  }

  private updateRule(rule: FollowUpRule, change: { enabled?: boolean; templateKey?: string }, done: string): void {
    this.savingRule = rule.key;
    this.growth.updateFollowUpRule(rule.key, change).subscribe({
      next: rules => { this.rules.data = rules; this.savingRule = null; this.toast.success(done); },
      error: err => {
        this.savingRule = null;
        this.rules.data = [...(this.rules.data ?? [])];
        this.toast.error(err?.error?.message || 'Relance non modifiée');
      }
    });
  }

  // ── Alerte d'incident ──
  private applyAlert(a: AlertSettings): void {
    this.alert.data = a;
    this.alertEnabled = a.enabled;
    this.alertThreshold = a.threshold;
  }

  get alertChanged(): boolean {
    const a = this.alert.data;
    return !!a && (a.enabled !== this.alertEnabled || a.threshold !== this.alertThreshold);
  }

  saveAlert(): void {
    const threshold = Math.round(Number(this.alertThreshold));
    if (!threshold || threshold < 1 || threshold > 1000) {
      this.toast.error('Le seuil va de 1 à 1000 erreurs');
      return;
    }
    this.savingAlert = true;
    this.growth.updateAlertSettings({ enabled: this.alertEnabled, threshold }).subscribe({
      next: a => { this.applyAlert(a); this.savingAlert = false; this.toast.success('Alerte enregistrée'); },
      error: err => { this.savingAlert = false; this.toast.error(err?.error?.message || 'Alerte non enregistrée'); }
    });
  }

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
