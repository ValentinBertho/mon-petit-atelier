import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import {
  InspectionItemCategory,
  defaultInspectionItems,
  inspectionCategoriesFor
} from '../../../core/models/inspection-report.model';

interface TemplateItem {
  id?: string;
  category: InspectionItemCategory;
  label: string;
  sortOrder: number;
}

@Component({
  selector: 'app-inspection-template-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './inspection-template-settings.component.html',
  styleUrl: './inspection-template-settings.component.scss'
})
export class InspectionTemplateSettingsComponent implements OnInit {
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  garageId = '';
  items: TemplateItem[] = [];
  loading = true;
  saving = false;

  /** Atelier vélo : catégories et points par défaut du vélo. */
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  readonly categories = inspectionCategoriesFor(this.isBikeWorkshop);
  readonly labelPlaceholder = this.isBikeWorkshop ? 'Ex : Chaîne (usure)' : 'Ex : Pneumatique avant gauche';

  ngOnInit(): void {
    this.garageId = this.authService.getGarageId() || '';
    if (!this.garageId) { this.loading = false; return; }
    this.load();
  }

  private load(): void {
    this.garageService.getInspectionTemplate(this.garageId).subscribe({
      next: (res) => {
        const serverItems = res.items || [];
        if (serverItems.length === 0) {
          this.items = this.getDefaultItems();
        } else {
          this.items = serverItems.map((it, idx) => ({
            id: it.id,
            category: it.category as InspectionItemCategory,
            label: it.label,
            sortOrder: idx
          }));
        }
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  private getDefaultItems(): TemplateItem[] {
    return defaultInspectionItems(this.isBikeWorkshop)
      .map((d, idx) => ({ category: d.category, label: d.label, sortOrder: idx }));
  }

  addItem(category: InspectionItemCategory): void {
    this.items.push({ category, label: '', sortOrder: this.items.length });
  }

  removeItem(index: number): void {
    this.items.splice(index, 1);
  }

  moveUp(index: number): void {
    if (index === 0) return;
    [this.items[index - 1], this.items[index]] = [this.items[index], this.items[index - 1]];
  }

  moveDown(index: number): void {
    if (index === this.items.length - 1) return;
    [this.items[index], this.items[index + 1]] = [this.items[index + 1], this.items[index]];
  }

  save(): void {
    if (this.items.some(it => !it.label.trim())) {
      this.toastService.error('Tous les points doivent avoir un libellé.');
      return;
    }
    this.saving = true;
    const payload = this.items.map((it, idx) => ({ category: it.category, label: it.label.trim(), sortOrder: idx }));
    this.garageService.saveInspectionTemplate(this.garageId, payload).subscribe({
      next: () => {
        this.saving = false;
        this.toastService.success('Template d\'inspection enregistré.');
      },
      error: () => {
        this.saving = false;
        this.toastService.error('Erreur lors de la sauvegarde.');
      }
    });
  }

  getCategoryLabel(cat: string): string {
    return this.categories.find(c => c.value === cat)?.label || cat;
  }
}
