import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RepairOrderTemplateService, RepairOrderTemplate, RepairOrderTemplateLine } from '../../../core/services/repair-order-template.service';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-or-template-settings',
  standalone: true,
  imports: [CommonModule, FormsModule, SpinnerComponent],
  templateUrl: './or-template-settings.component.html',
  styleUrl: './or-template-settings.component.scss'
})
export class OrTemplateSettingsComponent implements OnInit {
  private templateService = inject(RepairOrderTemplateService);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  templates: RepairOrderTemplate[] = [];
  catalogItems: WorkshopCatalogItem[] = [];
  selectedCatalogItemId = '';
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
    this.loadCatalog();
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

  loadCatalog(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.garageService.getCatalogItems(garageId).subscribe({
      next: (items) => { this.catalogItems = items.filter(i => i.active); },
      error: () => {}
    });
  }

  addFromCatalog(): void {
    const item = this.catalogItems.find(c => c.id === this.selectedCatalogItemId);
    if (!item) return;
    this.formLines.push({
      description: item.name,
      quantity: 1,
      unitPrice: item.defaultPriceHt ?? 0,
      tvaRate: item.tvaRate,
      lineType: item.lineType
    });
    this.selectedCatalogItemId = '';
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
    this.formLines.push({ description: '', quantity: 1, unitPrice: 0, tvaRate: 20, lineType: 'PART' });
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

  async deleteTemplate(t: RepairOrderTemplate): Promise<void> {
    if (!await this.confirmService.confirm(`Supprimer le template "${t.name}" ?`)) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.templateService.deleteTemplate(garageId, t.id).subscribe({
      next: () => { this.toastService.success('Template supprimé.'); this.loadTemplates(); },
      error: () => this.toastService.error('Erreur lors de la suppression.')
    });
  }
}
