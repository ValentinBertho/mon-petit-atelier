import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { InspectionReportService } from '../../../core/services/inspection-report.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import {
  InspectionReport,
  InspectionReportItem,
  InspectionItemCategory,
  InspectionItemStatus,
  INSPECTION_CATEGORIES
} from '../../../core/models/inspection-report.model';

const DEFAULT_ITEMS: { category: InspectionItemCategory; label: string }[] = [
  { category: 'TIRES',      label: 'Pneumatique avant gauche' },
  { category: 'TIRES',      label: 'Pneumatique avant droit' },
  { category: 'TIRES',      label: 'Pneumatique arrière gauche' },
  { category: 'TIRES',      label: 'Pneumatique arrière droit' },
  { category: 'BRAKES',     label: 'Freins avant' },
  { category: 'BRAKES',     label: 'Freins arrière' },
  { category: 'LIGHTING',   label: 'Feux avant' },
  { category: 'LIGHTING',   label: 'Feux arrière' },
  { category: 'LIGHTING',   label: 'Feux de position' },
  { category: 'BODYWORK',   label: 'Carrosserie générale' },
  { category: 'FLUIDS',     label: 'Niveau huile moteur' },
  { category: 'FLUIDS',     label: 'Liquide de frein' },
  { category: 'FLUIDS',     label: 'Liquide de refroidissement' },
  { category: 'SUSPENSION', label: 'Amortisseurs avant' },
  { category: 'SUSPENSION', label: 'Amortisseurs arrière' },
  { category: 'WINDSHIELD', label: 'Pare-brise' },
  { category: 'BATTERY',    label: 'Batterie' },
];

@Component({
  selector: 'app-inspection-report',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './inspection-report.component.html',
  styleUrl: './inspection-report.component.scss'
})
export class InspectionReportComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private inspectionService = inject(InspectionReportService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  repairOrderId = '';
  garageId = '';
  report: InspectionReport | null = null;
  loading = true;
  saving = false;
  sendingEmail = false;
  generatingQuote = false;

  notes = '';
  items: InspectionReportItem[] = [];

  readonly categories = INSPECTION_CATEGORIES;
  readonly statusOptions: { value: InspectionItemStatus; label: string; color: string }[] = [
    { value: 'GREEN',  label: '✅ Bon état',       color: 'green' },
    { value: 'ORANGE', label: '⚠️ À surveiller',    color: 'orange' },
    { value: 'RED',    label: '🔴 Attention',       color: 'red' },
  ];

  get groupedItems(): { category: InspectionItemCategory; label: string; items: InspectionReportItem[] }[] {
    return this.categories.map(cat => ({
      category: cat.value,
      label: cat.label,
      items: this.items.filter(item => item.category === cat.value)
    })).filter(g => g.items.length > 0);
  }

  get hasOrangeOrRed(): boolean {
    return this.items.some(item => item.status === 'ORANGE' || item.status === 'RED');
  }

  ngOnInit(): void {
    this.repairOrderId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';
    if (!this.repairOrderId || !this.garageId) { this.loading = false; return; }
    this.loadReport();
  }

  private loadReport(): void {
    this.inspectionService.getReport(this.garageId, this.repairOrderId).subscribe({
      next: (report) => {
        this.report = report;
        if (report) {
          this.notes = report.notes || '';
          this.items = report.items.map((item, idx) => ({ ...item, sortOrder: idx }));
        } else {
          this.initDefaultItems();
        }
        this.loading = false;
      },
      error: () => {
        this.initDefaultItems();
        this.loading = false;
      }
    });
  }

  private initDefaultItems(): void {
    this.items = DEFAULT_ITEMS.map((def, idx) => ({
      category: def.category,
      label: def.label,
      status: 'GREEN' as InspectionItemStatus,
      notes: '',
      includeInQuote: false,
      sortOrder: idx
    }));
  }

  addItem(category: InspectionItemCategory): void {
    this.items.push({
      category,
      label: '',
      status: 'GREEN',
      notes: '',
      includeInQuote: false,
      sortOrder: this.items.length
    });
  }

  removeItem(index: number): void {
    this.items.splice(index, 1);
  }

  setStatus(item: InspectionReportItem, status: InspectionItemStatus): void {
    item.status = status;
    if (status === 'ORANGE' || status === 'RED') {
      item.includeInQuote = true;
    }
  }

  saveReport(): void {
    this.saving = true;
    this.inspectionService.saveReport(this.garageId, this.repairOrderId, {
      notes: this.notes,
      items: this.items.map((item, idx) => ({
        category: item.category,
        label: item.label,
        status: item.status,
        notes: item.notes,
        photoUrl: item.photoUrl,
        includeInQuote: item.includeInQuote,
        sortOrder: idx
      }))
    }).subscribe({
      next: (saved) => {
        this.report = saved;
        this.saving = false;
        this.toastService.success('Rapport enregistré.');
      },
      error: () => {
        this.saving = false;
        this.toastService.error('Erreur lors de la sauvegarde.');
      }
    });
  }

  sendToClient(): void {
    if (!this.report?.id) { this.saveReport(); return; }
    this.sendingEmail = true;
    this.inspectionService.sendToClient(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: (updated) => {
        this.report = updated;
        this.sendingEmail = false;
        this.toastService.success('Rapport envoyé au client par email.');
      },
      error: () => {
        this.sendingEmail = false;
        this.toastService.error('Erreur lors de l\'envoi.');
      }
    });
  }

  generateQuote(): void {
    if (!this.report?.id) { this.toastService.error('Enregistrez d\'abord le rapport.'); return; }
    this.generatingQuote = true;
    this.inspectionService.generateQuote(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: () => {
        this.generatingQuote = false;
        this.toastService.success('Devis créé depuis le rapport. Retrouvez-le dans la liste des devis.');
        this.router.navigate(['/quotes']);
      },
      error: (err) => {
        this.generatingQuote = false;
        this.toastService.error(err.error?.message || 'Erreur lors de la création du devis.');
      }
    });
  }

  getCategoryLabel(cat: string): string {
    return this.categories.find(c => c.value === cat)?.label || cat;
  }
}
