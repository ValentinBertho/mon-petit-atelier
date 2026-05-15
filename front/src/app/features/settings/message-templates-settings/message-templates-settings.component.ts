import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';

@Component({
  selector: 'app-message-templates-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './message-templates-settings.component.html',
  styleUrl: './message-templates-settings.component.scss'
})
export class MessageTemplatesSettingsComponent implements OnInit {
  private templateService = inject(MessageTemplateService);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);

  templates: string[] = [];

  ngOnInit(): void {
    this.templates = this.templateService.getTemplates();
  }

  addTemplate(): void {
    this.templates.push('');
  }

  removeTemplate(index: number): void {
    this.templates.splice(index, 1);
  }

  save(): void {
    const nonEmpty = this.templates.filter(t => t.trim());
    if (nonEmpty.length === 0) {
      this.toastService.error('Ajoutez au moins un modèle de message.');
      return;
    }
    this.templateService.saveTemplates(nonEmpty);
    this.templates = nonEmpty;
    this.toastService.success('Modèles de messages enregistrés.');
  }

  async reset(): Promise<void> {
    if (!await this.confirmService.confirm('Restaurer les modèles par défaut ?')) return;
    this.templateService.resetToDefaults();
    this.templates = this.templateService.getTemplates();
    this.toastService.success('Modèles restaurés.');
  }
}
