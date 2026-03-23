import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { InspectionReportService } from '../../../core/services/inspection-report.service';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { FileUploadService } from '../../../core/services/file-upload.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import {
  InspectionReport,
  InspectionReportItem,
  InspectionItemCategory,
  InspectionItemStatus,
  INSPECTION_CATEGORIES
} from '../../../core/models/inspection-report.model';
import { GarageServiceModel, WorkshopCatalogItem } from '../../../core/models/garage.model';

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
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private fileUploadService = inject(FileUploadService);

  repairOrderId = '';
  garageId = '';
  report: InspectionReport | null = null;
  loading = true;
  saving = false;
  sendingEmail = false;
  generatingQuote = false;

  notes = '';
  items: InspectionReportItem[] = [];

  // Catalog data for linking
  services: GarageServiceModel[] = [];
  catalogItems: WorkshopCatalogItem[] = [];

  readonly categories = INSPECTION_CATEGORIES;
  readonly statusOptions: { value: InspectionItemStatus; label: string; color: string }[] = [
    { value: 'GREEN',  label: '✅ Bon état',    color: 'green' },
    { value: 'ORANGE', label: '⚠️ À surveiller', color: 'orange' },
    { value: 'RED',    label: '🔴 Attention',    color: 'red' },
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

    // Load report + catalog data in parallel
    forkJoin({
      report: this.inspectionService.getReport(this.garageId, this.repairOrderId).pipe(catchError(() => of(null))),
      services: this.garageService.getServices(this.garageId).pipe(catchError(() => of([]))),
      catalog: this.garageService.getCatalogItems(this.garageId).pipe(catchError(() => of([]))),
    }).subscribe({
      next: ({ report, services, catalog }) => {
        this.services = (services as GarageServiceModel[]).filter(s => s.active);
        this.catalogItems = (catalog as WorkshopCatalogItem[]).filter(c => c.active);
        if (report) {
          this.report = report;
          this.notes = report.notes || '';
          this.items = report.items.map((item, idx) => ({ ...item, sortOrder: idx }));
          this.loading = false;
        } else {
          this.loadTemplateItems();
        }
      },
      error: () => { this.loading = false; }
    });
  }

  private loadTemplateItems(): void {
    this.garageService.getInspectionTemplate(this.garageId).subscribe({
      next: (res) => {
        if (res.items && res.items.length > 0) {
          this.items = res.items.map((it, idx) => ({
            category: it.category as InspectionItemCategory,
            label: it.label,
            status: 'GREEN' as InspectionItemStatus,
            notes: '',
            includeInQuote: false,
            sortOrder: idx
          }));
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
    const defaults: { category: InspectionItemCategory; label: string }[] = [
      { category: 'TIRES',      label: 'Pneumatique avant gauche' },
      { category: 'TIRES',      label: 'Pneumatique avant droit' },
      { category: 'TIRES',      label: 'Pneumatique arrière gauche' },
      { category: 'TIRES',      label: 'Pneumatique arrière droit' },
      { category: 'BRAKES',     label: 'Freins avant' },
      { category: 'BRAKES',     label: 'Freins arrière' },
      { category: 'LIGHTING',   label: 'Feux avant' },
      { category: 'LIGHTING',   label: 'Feux arrière' },
      { category: 'BODYWORK',   label: 'Carrosserie générale' },
      { category: 'FLUIDS',     label: 'Niveau huile moteur' },
      { category: 'FLUIDS',     label: 'Liquide de frein' },
      { category: 'FLUIDS',     label: 'Liquide de refroidissement' },
      { category: 'SUSPENSION', label: 'Amortisseurs avant' },
      { category: 'SUSPENSION', label: 'Amortisseurs arrière' },
      { category: 'WINDSHIELD', label: 'Pare-brise' },
      { category: 'BATTERY',    label: 'Batterie' },
    ];
    this.items = defaults.map((d, idx) => ({
      category: d.category,
      label: d.label,
      status: 'GREEN' as InspectionItemStatus,
      notes: '',
      includeInQuote: false,
      sortOrder: idx
    }));
  }

  addItem(category: InspectionItemCategory): void {
    this.items.push({ category, label: '', status: 'GREEN', notes: '', includeInQuote: false, sortOrder: this.items.length });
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

  linkService(item: InspectionReportItem, serviceId: string): void {
    if (!serviceId) {
      item.serviceId = undefined;
      item.serviceName = undefined;
      return;
    }
    const svc = this.services.find(s => s.id === serviceId);
    item.serviceId = serviceId;
    item.serviceName = svc?.name;
    item.catalogItemId = undefined;
    item.catalogItemName = undefined;
  }

  linkCatalogItem(item: InspectionReportItem, catalogItemId: string): void {
    if (!catalogItemId) {
      item.catalogItemId = undefined;
      item.catalogItemName = undefined;
      return;
    }
    const cat = this.catalogItems.find(c => c.id === catalogItemId);
    item.catalogItemId = catalogItemId;
    item.catalogItemName = cat?.name;
    item.serviceId = undefined;
    item.serviceName = undefined;
  }

  clearLink(item: InspectionReportItem): void {
    item.serviceId = undefined;
    item.serviceName = undefined;
    item.catalogItemId = undefined;
    item.catalogItemName = undefined;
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
        sortOrder: idx,
        serviceId: item.serviceId || undefined,
        catalogItemId: item.catalogItemId || undefined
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

  countAlerts(items: InspectionReportItem[]): number {
    return items.filter(i => i.status === 'ORANGE' || i.status === 'RED').length;
  }

  // ── Flashcard mode ────────────────────────────────────────────────────────
  flashcardMode = false;
  flashcardIndex = 0;

  get flashcardItem(): InspectionReportItem | null {
    return this.items[this.flashcardIndex] ?? null;
  }

  startFlashcard(): void {
    this.flashcardIndex = 0;
    this.flashcardMode = true;
  }

  closeFlashcard(): void {
    this.flashcardMode = false;
  }

  flashcardSetStatus(status: InspectionItemStatus): void {
    const item = this.flashcardItem;
    if (!item) return;
    this.setStatus(item, status);
    if (status === 'GREEN') {
      this.flashcardNext();
    }
  }

  flashcardNext(): void {
    if (this.flashcardIndex < this.items.length - 1) {
      this.flashcardIndex++;
    } else {
      this.flashcardMode = false;
      this.toastService.success('Inspection terminée !');
    }
  }

  flashcardPrev(): void {
    if (this.flashcardIndex > 0) this.flashcardIndex--;
  }

  // ── Photo upload ──────────────────────────────────────────────────────────
  uploadingPhotoIndex: number | null = null;

  uploadPhoto(item: InspectionReportItem, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    const idx = this.items.indexOf(item);
    this.uploadingPhotoIndex = idx;
    this.fileUploadService.upload(file).subscribe({
      next: (url) => {
        item.photoUrl = url;
        this.uploadingPhotoIndex = null;
      },
      error: () => {
        this.uploadingPhotoIndex = null;
        this.toastService.error('Erreur lors de l\'upload de la photo.');
      }
    });
  }

  getCategoryLabel(cat: string): string {
    return this.categories.find(c => c.value === cat)?.label || cat;
  }

  getLinkedLabel(item: InspectionReportItem): string {
    if (item.serviceName) return '🔧 ' + item.serviceName;
    if (item.catalogItemName) return '🔩 ' + item.catalogItemName;
    return '';
  }
}
