import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RepairOrderTemplateService, RepairOrderTemplate, RepairOrderTemplateLine } from '../../../core/services/repair-order-template.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-or-template-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, SpinnerComponent],
  templateUrl: './or-template-settings.component.html',
  styleUrl: './or-template-settings.component.scss'
})
export class OrTemplateSettingsComponent implements OnInit {
  private templateService = inject(RepairOrderTemplateService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  templates: RepairOrderTemplate[] = [];
  loading = false;
  saving = false;

  showForm = false;
  editingId: string | null = null;
  formName = '';
  formDescription = '';
  formLines: RepairOrderTemplateLine[] = [];

  lineTypeLabels: Record<string, string> = { PART: 'Pièce', LABOR: 'M.O.', OTHER: 'Autre' };

  ngOnInit(): void {
    this.loadTemplates();
  }

  loadTemplates(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loading = true;
    this.templateService.getTemplates(garageId).subscribe({
      next: (t) => { this.templates = t; this.loading = false; },
      error: () => { this.loading = false; this.toastService.error('Erreur lors du chargement des templates.'); }
    });
  }

  openCreate(): void {
    this.editingId = null;
    this.formName = '';
    this.formDescription = '';
    this.formLines = [];
    this.showForm = true;
  }

  openEdit(t: RepairOrderTemplate): void {
    this.editingId = t.id;
    this.formName = t.name;
    this.formDescription = t.description || '';
    this.formLines = t.lines.map(l => ({ ...l }));
    this.showForm = true;
  }

  cancelForm(): void {
    this.showForm = false;
  }

  addLine(): void {
    this.formLines.push({ description: '', quantity: 1, unitPrice: 0, lineType: 'PART' });
  }

  removeLine(i: number): void {
    this.formLines.splice(i, 1);
  }

  saveTemplate(): void {
    if (!this.formName.trim()) { this.toastService.error('Le nom du template est requis.'); return; }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.saving = true;
    const request = { name: this.formName.trim(), description: this.formDescription || undefined, lines: this.formLines };
    const obs = this.editingId
      ? this.templateService.updateTemplate(garageId, this.editingId, request)
      : this.templateService.createTemplate(garageId, request);
    obs.subscribe({
      next: () => {
        this.toastService.success(this.editingId ? 'Template mis à jour.' : 'Template créé.');
        this.saving = false;
        this.showForm = false;
        this.loadTemplates();
      },
      error: () => { this.saving = false; this.toastService.error('Erreur lors de la sauvegarde.'); }
    });
  }

  deleteTemplate(t: RepairOrderTemplate): void {
    if (!confirm(`Supprimer le template "${t.name}" ?`)) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.templateService.deleteTemplate(garageId, t.id).subscribe({
      next: () => { this.toastService.success('Template supprimé.'); this.loadTemplates(); },
      error: () => this.toastService.error('Erreur lors de la suppression.')
    });
  }
}
