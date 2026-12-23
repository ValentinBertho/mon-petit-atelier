import { Component, DoCheck, OnDestroy, OnInit, inject } from '@angular/core';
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
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { FileUploadService } from '../../../core/services/file-upload.service';
import { InspectionDraft, InspectionDraftService } from '../../../core/services/inspection-draft.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import {
  InspectionReport,
  InspectionReportItem,
  InspectionReportRequest,
  InspectionItemCategory,
  InspectionItemStatus,
  INSPECTION_CATEGORIES,
  CatalogItemRef,
  defaultInspectionItems,
  inspectionCategoriesFor
} from '../../../core/models/inspection-report.model';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';

/** Une photo pas encore sur le serveur : l'original est gardé pour pouvoir la renvoyer sans la reprendre. */
interface PendingPhoto {
  file: File;
  previewUrl: string;
  failed: boolean;
  message?: string;
}

/** Une interruption plus longue rouvre le rapport, pas le plein écran. */
const RESUME_FULLSCREEN_MS = 30 * 60 * 1000;

@Component({
  selector: 'app-inspection-report',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent],
  templateUrl: './inspection-report.component.html',
  styleUrl: './inspection-report.component.scss'
})
export class InspectionReportComponent implements OnInit, DoCheck, OnDestroy {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private inspectionService = inject(InspectionReportService);
  private garageService = inject(GarageService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private fileUploadService = inject(FileUploadService);
  private confirm = inject(ConfirmDialogService);
  private draftService = inject(InspectionDraftService);

  repairOrderId = '';
  garageId = '';
  report: InspectionReport | null = null;
  loading = true;
  /** Le rapport n'a pas pu être lu : on ne montre pas une grille vide, l'enregistrer écraserait l'existant. */
  loadFailed = false;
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
    { value: 'GREEN',  label: 'Bon état' },
    { value: 'ORANGE', label: 'À surveiller' },
    { value: 'RED',    label: 'Attention requise' },
  ];

  get groupedItems(): { category: InspectionItemCategory; label: string; items: InspectionReportItem[] }[] {
    return this.categories.map(cat => ({
      category: cat.value,
      label: cat.label,
      items: this.items.filter(item => item.category === cat.value)
    })).filter(g => g.items.length > 0);
  }

  get hasOrangeOrRed(): boolean {
    return this.items.some(item => this.isAlert(item));
  }

  get hasItemForQuote(): boolean {
    return this.items.some(item => this.isAlert(item) && item.includeInQuote);
  }

  private isAlert(item: InspectionReportItem): boolean {
    return item.status === 'ORANGE' || item.status === 'RED';
  }

  /** Contenu du dernier rapport enregistré (ou de la grille de départ) : tout écart est à enregistrer. */
  private savedContent = '';
  private base = 'new';
  private lastDraft = '';
  private ready = false;

  /** Saisie retrouvée sur l'appareil et remise à l'écran. */
  restoredAt: number | null = null;
  /** Saisie retrouvée, mais le rapport a été enregistré ailleurs depuis : l'utilisateur choisit. */
  outdatedDraft: InspectionDraft | null = null;

  get hasUnsavedChanges(): boolean {
    return this.ready && this.contentKey() !== this.savedContent;
  }

  ngOnInit(): void {
    this.repairOrderId = this.route.snapshot.paramMap.get('id') || '';
    this.garageId = this.authService.getGarageId() || '';
    if (!this.repairOrderId || !this.garageId) { this.loading = false; return; }
    this.load();
  }

  load(): void {
    this.loading = true;
    this.loadFailed = false;
    forkJoin({
      report: this.inspectionService.getReport(this.garageId, this.repairOrderId),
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
          this.startEditing();
        } else {
          this.loadTemplateItems();
        }
      },
      error: () => {
        this.loading = false;
        this.loadFailed = true;
      }
    });
  }

  // ── Saisie gardée sur l'appareil ──────────────────────────────────────────

  private startEditing(): void {
    this.base = this.versionOf(this.report);
    this.savedContent = this.contentKey();
    const draft = this.draftService.load(this.repairOrderId);
    if (draft && draft.base === this.base) {
      this.restore(draft);
    } else if (draft) {
      this.outdatedDraft = draft;
    }
    this.ready = true;
    this.loading = false;
  }

  private restore(draft: InspectionDraft): void {
    this.notes = draft.notes;
    this.items = draft.items;
    this.restoredAt = draft.savedAt;
    if (draft.position !== null && Date.now() - draft.savedAt < RESUME_FULLSCREEN_MS) {
      this.flashcardIndex = Math.min(draft.position, this.items.length - 1);
      this.flashcardMode = this.items.length > 0;
    }
  }

  useOutdatedDraft(): void {
    if (!this.outdatedDraft) return;
    this.restore(this.outdatedDraft);
    this.outdatedDraft = null;
  }

  discardOutdatedDraft(): void {
    this.outdatedDraft = null;
    this.draftService.remove(this.repairOrderId);
  }

  /** Abandonne la saisie reprise et revient au rapport enregistré. */
  async discardRestored(): Promise<void> {
    const ok = await this.confirm.confirm({
      title: 'Abandonner cette saisie ?',
      message: 'Les points, notes et photos ajoutés depuis le dernier enregistrement seront perdus.',
      confirmLabel: 'Abandonner', cancelLabel: 'Annuler', danger: true
    });
    if (!ok) return;
    this.draftService.remove(this.repairOrderId);
    this.restoredAt = null;
    this.ready = false;
    this.flashcardMode = false;
    this.pendingPhotos.forEach(photo => URL.revokeObjectURL(photo.previewUrl));
    this.pendingPhotos.clear();
    this.load();
  }

  /** Chaque changement est gardé aussitôt : un téléphone peut fermer la page sans prévenir. */
  ngDoCheck(): void {
    this.keepDraft();
  }

  ngOnDestroy(): void {
    this.pendingPhotos.forEach(photo => URL.revokeObjectURL(photo.previewUrl));
  }

  private keepDraft(): void {
    // Tant que l'utilisateur n'a pas choisi, son ancienne saisie n'est pas remplacée.
    if (!this.ready || this.outdatedDraft) return;
    const content = this.contentKey();
    const position = this.flashcardMode ? this.flashcardIndex : null;
    const state = `${position}|${content}`;
    if (state === this.lastDraft) return;
    this.lastDraft = state;
    if (content === this.savedContent) {
      this.draftService.remove(this.repairOrderId);
    } else {
      this.draftService.save(this.repairOrderId, {
        base: this.base, savedAt: Date.now(), notes: this.notes, items: this.items, position
      });
    }
  }

  private contentKey(): string {
    return JSON.stringify(this.toRequest());
  }

  /** Les points sont recréés à chaque enregistrement : leurs identifiants disent si le rapport a changé. */
  private versionOf(report: InspectionReport | null): string {
    return report ? [report.id, ...report.items.map(item => item.id)].join() : 'new';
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
        this.startEditing();
      },
      error: () => {
        this.initDefaultItems();
        this.startEditing();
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
    this.dropPendingPhoto(this.items[index]);
    this.items.splice(index, 1);
  }

  setStatus(item: InspectionReportItem, status: InspectionItemStatus): void {
    const wasAlert = this.isAlert(item);
    item.status = status;
    if (this.isAlert(item)) {
      // Passer d'orange à rouge ne recoche pas un point écarté du devis.
      if (!wasAlert) item.includeInQuote = true;
    } else {
      // Corriger un orange touché par erreur : un point en bon état n'a rien à faire dans le devis.
      item.includeInQuote = false;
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

  private toRequest(): InspectionReportRequest {
    return {
      notes: this.notes,
      items: this.items.map((item, idx) => ({
        category: item.category,
        label: item.label.trim() || this.getCategoryLabel(item.category),
        status: item.status,
        notes: item.notes,
        photoUrl: item.photoUrl,
        includeInQuote: item.includeInQuote,
        sortOrder: idx,
        catalogItemIds: (item.catalogItems || []).map(c => c.id)
      }))
    };
  }

  saveReport(): void {
    this.save(() => {
      const failed = this.failedPhotoCount;
      const left = this.uncheckedCount;
      if (failed > 0) {
        this.toastService.error(failed === 1
          ? 'Rapport enregistré sans une photo : renvoyez-la.'
          : `Rapport enregistré sans ${failed} photos : renvoyez-les.`);
      } else if (left > 0) {
        this.toastService.success(left === 1
          ? 'Rapport enregistré. 1 point reste à vérifier.'
          : `Rapport enregistré. ${left} points restent à vérifier.`);
      } else {
        this.toastService.success('Rapport enregistré.');
      }
    });
  }

  /** Enregistre une fois les photos en cours arrivées, puis enchaîne. */
  private save(then: () => void): void {
    if (this.saving) return;
    this.saving = true;
    if (this.sendingPhotoCount > 0) {
      this.afterPhotos = () => { this.saving = false; this.save(then); };
      return;
    }
    const content = this.contentKey();
    this.inspectionService.saveReport(this.garageId, this.repairOrderId, this.toRequest()).subscribe({
      next: (saved) => {
        this.report = saved;
        this.base = this.versionOf(saved);
        this.savedContent = content;
        this.lastDraft = '';
        this.restoredAt = null;
        this.outdatedDraft = null;
        this.saving = false;
        then();
      },
      error: () => {
        this.saving = false;
        this.toastService.error('Rapport non enregistré. Votre saisie reste sur cet appareil.');
      }
    });
  }

  /** L'e-mail, le devis et le PDF partent du rapport enregistré : ce qui est à l'écran l'est d'abord. */
  private withSavedReport(action: (reportId: string) => void): void {
    if (this.report?.id && !this.hasUnsavedChanges && this.sendingPhotoCount === 0) {
      action(this.report.id);
      return;
    }
    this.save(() => action(this.report!.id));
  }

  get uncheckedCount(): number {
    return this.items.filter(i => i.status === 'UNCHECKED').length;
  }

  get checkedCount(): number {
    return this.items.length - this.uncheckedCount;
  }

  /** Les points restants n'ont rien montré : on les passe en bon état d'un geste. */
  markRemainingGreen(): void {
    this.items.filter(i => i.status === 'UNCHECKED').forEach(i => this.setStatus(i, 'GREEN'));
  }

  sendToClient(): void {
    if (this.uncheckedCount > 0) {
      this.toastService.error(this.uncheckedCount === 1
        ? '1 point n\'est pas encore vérifié.'
        : `${this.uncheckedCount} points ne sont pas encore vérifiés.`);
      return;
    }
    if (this.failedPhotoCount > 0) {
      this.toastService.error('Une photo n\'est pas partie : renvoyez-la ou retirez-la avant l\'envoi.');
      return;
    }
    this.withSavedReport(reportId => this.emailReport(reportId));
  }

  private emailReport(reportId: string): void {
    this.sendingEmail = true;
    this.inspectionService.sendToClient(this.garageId, this.repairOrderId, reportId).subscribe({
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
    if (!this.hasItemForQuote) {
      this.toastService.error('Cochez « Inclure dans le devis » sur au moins un point.');
      return;
    }
    this.withSavedReport(reportId => this.createQuote(reportId));
  }

  private createQuote(reportId: string): void {
    this.generatingQuote = true;
    this.inspectionService.generateQuote(this.garageId, this.repairOrderId, reportId).subscribe({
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
    this.withSavedReport(reportId => this.fetchPdf(reportId));
  }

  private fetchPdf(reportId: string): void {
    this.downloadingPdf = true;
    this.inspectionService.downloadPdf(this.garageId, this.repairOrderId, reportId).subscribe({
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

  /** Reprend au premier point pas encore vérifié. */
  startFlashcard(): void {
    this.flashcardIndex = Math.max(0, this.items.findIndex(item => item.status === 'UNCHECKED'));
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
      this.saveReport();
    }
  }

  flashcardPrev(): void {
    if (this.flashcardIndex > 0) this.flashcardIndex--;
  }

  // ── Photos ────────────────────────────────────────────────────────────────
  /** Envois en cours ou refusés, par point : on passe au point suivant sans attendre. */
  readonly pendingPhotos = new Map<InspectionReportItem, PendingPhoto>();
  private afterPhotos: (() => void) | null = null;

  get sendingPhotoCount(): number {
    return [...this.pendingPhotos.values()].filter(photo => !photo.failed).length;
  }

  get failedPhotoCount(): number {
    return [...this.pendingPhotos.values()].filter(photo => photo.failed).length;
  }

  takePhoto(item: InspectionReportItem, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // Vidé pour pouvoir reprendre la même photo après un échec ou un retrait.
    input.value = '';
    if (!file) return;
    this.dropPendingPhoto(item);
    this.sendPhoto(item, { file, previewUrl: URL.createObjectURL(file), failed: false });
  }

  retryPhoto(item: InspectionReportItem): void {
    const photo = this.pendingPhotos.get(item);
    if (photo) this.sendPhoto(item, { ...photo, failed: false, message: undefined });
  }

  removePhoto(item: InspectionReportItem): void {
    this.dropPendingPhoto(item);
    item.photoUrl = undefined;
  }

  private sendPhoto(item: InspectionReportItem, photo: PendingPhoto): void {
    this.pendingPhotos.set(item, photo);
    this.fileUploadService.uploadPhoto(photo.file).subscribe({
      next: (url) => {
        // Retirée ou reprise pendant l'envoi : cette photo-là ne compte plus.
        if (this.pendingPhotos.get(item) !== photo) return;
        item.photoUrl = url;
        this.dropPendingPhoto(item);
        this.keepDraft();
      },
      error: (err) => {
        if (this.pendingPhotos.get(item) !== photo) return;
        photo.failed = true;
        photo.message = err?.error?.error;
        this.continueAfterPhotos();
      }
    });
  }

  private dropPendingPhoto(item: InspectionReportItem): void {
    const photo = this.pendingPhotos.get(item);
    if (!photo) return;
    URL.revokeObjectURL(photo.previewUrl);
    this.pendingPhotos.delete(item);
    this.continueAfterPhotos();
  }

  private continueAfterPhotos(): void {
    if (this.sendingPhotoCount > 0 || !this.afterPhotos) return;
    const next = this.afterPhotos;
    this.afterPhotos = null;
    next();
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
    this.withSavedReport(reportId => this.openPreview(reportId));
  }

  private openPreview(reportId: string): void {
    this.loadingPreview = true;
    this.inspectionService.downloadPdf(this.garageId, this.repairOrderId, reportId).subscribe({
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
