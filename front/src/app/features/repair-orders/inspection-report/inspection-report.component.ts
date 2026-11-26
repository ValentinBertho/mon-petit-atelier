import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { InspectionReportService } from '../../../core/services/inspection-report.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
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
  INSPECTION_CATEGORIES,
  CatalogItemRef,
  defaultInspectionItems,
  inspectionCategoriesFor
} from '../../../core/models/inspection-report.model';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';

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
  private sanitizer = inject(DomSanitizer);
  private inspectionService = inject(InspectionReportService);
  private garageService = inject(GarageService);
  private repairOrderService = inject(RepairOrderService);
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
  downloadingPdf = false;

  notes = '';
  items: InspectionReportItem[] = [];

  // Only catalog items (no services)
  catalogItems: WorkshopCatalogItem[] = [];

  readonly categories = INSPECTION_CATEGORIES;
  /** Catégories proposées pour un nouveau point, selon le véhicule de l'OR. */
  addableCategories = inspectionCategoriesFor(false);

  /** Le véhicule de l'OR est un vélo : points et catégories du vélo. */
  isBike = false;
  /** Vélo électrique ; `undefined` si le type n'est pas renseigné. */
  private isElectricBike: boolean | undefined;
  readonly statusOptions: { value: InspectionItemStatus; label: string }[] = [
    { value: 'GREEN',  label: '✅ Bon état' },
    { value: 'ORANGE', label: '⚠️ À surveiller' },
    { value: 'RED',    label: '🔴 Attention' },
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

    forkJoin({
      report: this.inspectionService.getReport(this.garageId, this.repairOrderId).pipe(catchError(() => of(null))),
      catalog: this.garageService.getCatalogItems(this.garageId).pipe(catchError(() => of([]))),
      order: this.repairOrderService.getRepairOrder(this.garageId, this.repairOrderId).pipe(catchError(() => of(null))),
    }).subscribe({
      next: ({ report, catalog, order }) => {
        this.isBike = order?.vehicleType === 'CYCLE';
        this.isElectricBike = order?.bikeType ? order.bikeType === 'ELECTRIC' : undefined;
        this.addableCategories = inspectionCategoriesFor(this.isBike);
        this.catalogItems = (catalog as WorkshopCatalogItem[]).filter(c => c.active);
        if (report) {
          this.report = report;
          this.notes = report.notes || '';
          this.items = report.items.map((item, idx) => ({
            ...item,
            catalogItems: item.catalogItems || [],
            sortOrder: idx
          }));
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
        // Le modèle de l'atelier suit son activité : un vélo reçu par un garage auto
        // prend les points vélo par défaut plutôt qu'une liste de pneus et de pare-brise.
        const templateFitsVehicle = !this.isBike || this.authService.isBikeWorkshop();
        if (templateFitsVehicle && res.items && res.items.length > 0) {
          this.items = res.items.map((it, idx) => ({
            category: it.category as InspectionItemCategory,
            label: it.label,
            status: 'UNCHECKED' as InspectionItemStatus,
            notes: '',
            includeInQuote: false,
            catalogItems: [],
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
    const defaults = defaultInspectionItems(this.isBike, this.isElectricBike);
    this.items = defaults.map((d, idx) => ({
      category: d.category,
      label: d.label,
      status: 'UNCHECKED' as InspectionItemStatus,
      notes: '',
      includeInQuote: false,
      catalogItems: [],
      sortOrder: idx
    }));
  }

  addItem(category: InspectionItemCategory): void {
    this.items.push({ category, label: '', status: 'UNCHECKED', notes: '', includeInQuote: false, catalogItems: [], sortOrder: this.items.length });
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

  // ── Catalog item multi-link ───────────────────────────────────────────────

  addCatalogItem(item: InspectionReportItem, catalogItemId: string): void {
    if (!catalogItemId) return;
    if (!item.catalogItems) item.catalogItems = [];
    if (item.catalogItems.some(c => c.id === catalogItemId)) return; // already added
    const cat = this.catalogItems.find(c => c.id === catalogItemId);
    if (cat) {
      item.catalogItems.push({ id: cat.id, name: cat.name });
    }
  }

  removeCatalogItem(item: InspectionReportItem, catalogItemId: string): void {
    if (!item.catalogItems) return;
    item.catalogItems = item.catalogItems.filter(c => c.id !== catalogItemId);
  }

  availableCatalogItems(item: InspectionReportItem): WorkshopCatalogItem[] {
    const linked = (item.catalogItems || []).map(c => c.id);
    return this.catalogItems.filter(c => !linked.includes(c.id));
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
        catalogItemIds: (item.catalogItems || []).map(c => c.id)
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

  get uncheckedCount(): number {
    return this.items.filter(i => i.status === 'UNCHECKED').length;
  }

  get checkedCount(): number {
    return this.items.length - this.uncheckedCount;
  }

  /** Les points restants n'ont rien montré : on les passe en bon état d'un geste. */
  markRemainingGreen(): void {
    this.items.filter(i => i.status === 'UNCHECKED').forEach(i => i.status = 'GREEN');
  }

  sendToClient(): void {
    if (this.uncheckedCount > 0) {
      this.toastService.error(this.uncheckedCount === 1
        ? '1 point n\'est pas encore vérifié.'
        : `${this.uncheckedCount} points ne sont pas encore vérifiés.`);
      return;
    }
    if (!this.report?.id) { this.saveReport(); return; }
    this.sendingEmail = true;
    this.inspectionService.sendToClient(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: (updated) => {
        this.report = updated;
        this.sendingEmail = false;
        this.toastService.success('Rapport envoyé au client avec le PDF en pièce jointe.');
      },
      error: (err) => {
        this.sendingEmail = false;
        this.toastService.error(err?.error?.message || 'Erreur lors de l\'envoi.');
      }
    });
  }

  generateQuote(): void {
    if (!this.report?.id) { this.toastService.error('Enregistrez d\'abord le rapport.'); return; }
    this.generatingQuote = true;
    this.inspectionService.generateQuote(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: (resp) => {
        this.generatingQuote = false;
        this.toastService.success('Devis créé depuis le rapport.');
        if (resp.createdQuoteId) {
          this.router.navigate(['/quotes', resp.createdQuoteId]);
        } else {
          this.router.navigate(['/quotes']);
        }
      },
      error: (err) => {
        this.generatingQuote = false;
        this.toastService.error(err.error?.message || 'Erreur lors de la création du devis.');
      }
    });
  }

  downloadPdf(): void {
    if (!this.report?.id) { this.toastService.error('Enregistrez d\'abord le rapport.'); return; }
    this.downloadingPdf = true;
    this.inspectionService.downloadPdf(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Rapport-inspection-${this.report!.repairOrderNumber}.pdf`;
        a.click();
        window.URL.revokeObjectURL(url);
        this.downloadingPdf = false;
        this.toastService.success('PDF téléchargé.');
      },
      error: () => {
        this.downloadingPdf = false;
        this.toastService.error('Erreur lors du téléchargement.');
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

  // ── PDF Preview ───────────────────────────────────────────────────────────
  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;
  loadingPreview = false;

  previewPdf(): void {
    if (!this.report?.id) { this.toastService.error('Enregistrez d\'abord le rapport.'); return; }
    this.loadingPreview = true;
    this.inspectionService.downloadPdf(this.garageId, this.repairOrderId, this.report.id).subscribe({
      next: (blob) => {
        if (this.rawPdfBlobUrl) URL.revokeObjectURL(this.rawPdfBlobUrl);
        this.rawPdfBlobUrl = URL.createObjectURL(blob);
        this.pdfPreviewUrl = this.sanitizer.bypassSecurityTrustResourceUrl(this.rawPdfBlobUrl);
        this.showPdfPreview = true;
        this.loadingPreview = false;
      },
      error: () => { this.loadingPreview = false; this.toastService.error('Impossible de charger le PDF.'); }
    });
  }

  closePdfPreview(): void {
    this.showPdfPreview = false;
    if (this.rawPdfBlobUrl) { URL.revokeObjectURL(this.rawPdfBlobUrl); this.rawPdfBlobUrl = null; }
    this.pdfPreviewUrl = null;
  }
}
