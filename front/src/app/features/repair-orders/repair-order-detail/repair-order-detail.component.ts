import { Component, ElementRef, HostListener, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { catchError, of, switchMap } from 'rxjs';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { VehicleReceptionService } from '../../../core/services/vehicle-reception.service';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { InspectionReportService } from '../../../core/services/inspection-report.service';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { InspectionReport, InspectionReportItem } from '../../../core/models/inspection-report.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';

@Component({
  selector: 'app-repair-order-detail',
  standalone: true,
  imports: [
    CommonModule, FormsModule, RouterLink,
    SpinnerComponent, ModalComponent, BreadcrumbComponent, InternalNotesComponent,
    CarSideComponent,
  ],
  templateUrl: './repair-order-detail.component.html',
  styleUrls: ['./repair-order-detail.component.scss', '../../invoices/billing-window.scss']
})
export class RepairOrderDetailComponent implements OnInit {
  @ViewChild('signatureCanvas') signatureCanvas?: ElementRef<HTMLCanvasElement>;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private repairOrderService = inject(RepairOrderService);

  get offlineCopyAt(): Date | null {
    return this.repairOrderService.offlineCopyAt;
  }
  private invoiceService = inject(InvoiceService);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  /** Facturation réservée au propriétaire : l'API refuse le mécanicien. */
  readonly isOwner = this.authService.isGarageOwner();
  /** Atelier vélo : pas de kilométrage. */
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  private inspectionService = inject(InspectionReportService);
  private receptionService = inject(VehicleReceptionService);
  private toastService = inject(ToastService);
  private confirmService = inject(ConfirmDialogService);
  private messageTemplateService = inject(MessageTemplateService);

  get messageTemplates(): string[] { return this.messageTemplateService.getTemplates(); }

  repairOrder: RepairOrder | null = null;
  inspectionReport: InspectionReport | null = null;
  receptions: any[] = [];
  loading = true;

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Ordres de réparation', link: '/repair-orders' }];
    if (this.repairOrder) items.push({ label: this.repairOrder.orderNumber });
    return items;
  }

  updatingStatus = false;
  creatingInvoice = false;
  duplicating = false;
  showSignatureModal = false;
  showMessageModal = false;
  showMoreActions = false;
  showCloseModal = false;
  closeForm: { nextServiceMonths: number | null; mileageAtExit: number | null; notifyClient: boolean } = { nextServiceMonths: null, mileageAtExit: null, notifyClient: true };

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as HTMLElement;
    if (!target.closest('.ord-more-menu')) this.showMoreActions = false;
  }
  messageText = '';
  sendingMessage = false;
  private drawing = false;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon', IN_PROGRESS: 'En cours', WAITING_PARTS: 'Attente pièces',
    COMPLETED: 'Terminé', INVOICED: 'Facturé', CANCELLED: 'Annulé'
  };

  async cancelRepairOrder(): Promise<void> {
    if (!await this.confirmService.confirm('Annuler cet ordre de réparation ? Il sera masqué de la liste principale.')) return;
    this.updateStatus('CANCELLED');
  }

  openCloseModal(): void { this.closeForm = { nextServiceMonths: null, mileageAtExit: null, notifyClient: true }; this.showCloseModal = true; }
  cancelCloseModal(): void { this.showCloseModal = false; }

  confirmClose(): void {
    this.showCloseModal = false;
    const { nextServiceMonths, mileageAtExit, notifyClient } = this.closeForm;
    const needsUpdate = nextServiceMonths || mileageAtExit;

    if (needsUpdate && this.repairOrder) {
      const garageId = this.authService.getGarageId();
      if (!garageId) return;
      const ro = this.repairOrder;
      const nextServiceDate = nextServiceMonths
        ? (() => { const d = new Date(); d.setMonth(d.getMonth() + nextServiceMonths); return d.toISOString().split('T')[0]; })()
        : ro.nextServiceDate;
      this.updatingStatus = true;
      this.repairOrderService.updateRepairOrder(garageId, ro.id, {
        clientId: ro.clientId, vehicleId: ro.vehicleId, mechanicId: ro.mechanicId,
        mileageAtEntry: ro.mileageAtEntry, mileageAtExit: mileageAtExit ?? undefined,
        nextMotDate: ro.nextMotDate, nextServiceDate,
        lines: ro.lines?.map(l => ({ description: l.description, quantity: l.quantity, unitPrice: l.unitPrice, tvaRate: l.tvaRate, lineType: l.lineType }))
      }).subscribe({
        next: (updated) => {
          this.repairOrder = updated;
          this.doCompleteWithNotify(notifyClient);
        },
        error: () => { this.updatingStatus = false; this.toastService.error('Erreur lors de l\'enregistrement.'); }
      });
    } else {
      this.doCompleteWithNotify(notifyClient);
    }
  }

  private doCompleteWithNotify(notifyClient: boolean): void {
    if (notifyClient && this.repairOrder) {
      const garageId = this.authService.getGarageId();
      if (garageId) {
        const msg = 'Votre véhicule est prêt, vous pouvez venir le récupérer à votre convenance.';
        this.repairOrderService.sendMessage(garageId, this.repairOrder.id, msg).subscribe();
      }
    }
    this.updateStatus('COMPLETED');
  }

  getNextServiceDatePreview(): string {
    if (!this.closeForm.nextServiceMonths) return '';
    const d = new Date();
    d.setMonth(d.getMonth() + this.closeForm.nextServiceMonths);
    return d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' });
  }

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const id = params.get('id');
      const garageId = this.authService.getGarageId();
      if (!id || !garageId) return;
      this.loading = true;
      this.repairOrder = null;
      this.inspectionReport = null;
      this.repairOrderService.getRepairOrder(garageId, id).subscribe({
        next: (ro) => {
          this.repairOrder = ro;
          this.loading = false;
          // Depuis « À traiter » > Facturer : la fenêtre de facturation s'ouvre directement.
          if (this.route.snapshot.queryParamMap.get('facturer') && ro.status === 'COMPLETED'
              && !ro.linkedInvoiceId && this.isOwner) {
            this.openBillModal();
          }
          this.inspectionService.getReport(garageId, id).pipe(
            catchError(() => of(null))
          ).subscribe(report => { this.inspectionReport = report; });
          this.loadReceptions(garageId, id);
        },
        error: () => this.loading = false
      });
    });
  }

  // ── Vehicle reception (PV) ────────────────────────────────────────────────

  private loadReceptions(garageId: string, repairOrderId: string): void {
    this.receptionService.getByRepairOrder(garageId, repairOrderId).pipe(
      catchError(() => of([]))
    ).subscribe(list => { this.receptions = list || []; });
  }

  canCreateExitReception(): boolean {
    const s = this.repairOrder?.status;
    return s === 'COMPLETED' || s === 'IN_PROGRESS';
  }

  getReceptionLabel(type: string): string {
    return type === 'EXIT' ? 'Sortie' : 'Entrée';
  }

  // ── Inspection helpers ────────────────────────────────────────────────────

  get inspectionItems(): InspectionReportItem[] {
    return this.inspectionReport?.items || [];
  }

  get okCount(): number { return this.inspectionItems.filter(i => i.status === 'GREEN').length; }
  get warnCount(): number { return this.inspectionItems.filter(i => i.status === 'ORANGE').length; }
  get badCount(): number { return this.inspectionItems.filter(i => i.status === 'RED').length; }

  /** Category → icon SVG path data */
  getCategoryIcon(category: string): string {
    const icons: Record<string, string> = {
      TIRES:      'M12 2a10 10 0 1 0 0 20A10 10 0 0 0 12 2zm0 4a6 6 0 1 1 0 12A6 6 0 0 1 12 6zm0 3a3 3 0 1 0 0 6 3 3 0 0 0 0-6z',
      BRAKES:     'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 14c-2.21 0-4-1.79-4-4s1.79-4 4-4 4 1.79 4 4-1.79 4-4 4z',
      FLUIDS:     'M12 2c0 0-7 7.5-7 12a7 7 0 0 0 14 0c0-4.5-7-12-7-12z',
      BATTERY:    'M7 7h2V5h6v2h2a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zm2 3v6h2v-2h2v2h2v-6H9z',
      LIGHTING:   'M12 2a7 7 0 0 1 7 7c0 2.88-1.73 5.37-4.24 6.5L14 17H10l-.76-1.5C6.73 14.37 5 11.88 5 9a7 7 0 0 1 7-7zm-1 16h2v2h-2z',
      SUSPENSION: 'M12 2L4 6v6c0 5.55 3.84 10.74 8 12 4.16-1.26 8-6.45 8-12V6l-8-4z',
      WINDSHIELD: 'M3 7l5-5h8l5 5v10l-5 5H8l-5-5V7zm9 11a1 1 0 1 0 0-2 1 1 0 0 0 0 2zm0-4V9',
      BODYWORK:   'M5 4h14l2 7H3L5 4zm0 7v9h14v-9H5zm3 3h8v2H8v-2z',
      DRIVETRAIN: 'M7 12a3 3 0 1 0 0-.01zm10 0a3 3 0 1 0 0-.01zM7 9h10M7 15h10',
      WHEELS:     'M12 2a10 10 0 1 0 0 20A10 10 0 0 0 12 2zm0 2v16M4 12h16M6.3 6.3l11.4 11.4M17.7 6.3L6.3 17.7',
      FRAME:      'M5 18l5-10h6l3 10M10 8l3 10M5 18h8',
      OTHER:      'M12 2a10 10 0 1 0 0 20A10 10 0 0 0 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z',
    };
    return icons[category] || icons['OTHER'];
  }

  getItemStatusColor(status: string): string {
    if (status === 'RED')    return 'var(--danger, #B2382A)';
    if (status === 'ORANGE') return 'var(--warning, #C97A0F)';
    return 'var(--success, #2D6A4F)';
  }

  getItemStatusBg(status: string): string {
    if (status === 'RED')    return 'var(--danger-bg, #FDECEA)';
    if (status === 'ORANGE') return 'var(--warning-bg, #FEF3CD)';
    return 'var(--success-bg, #D1FAE5)';
  }

  getItemStatusLabel(status: string): string {
    if (status === 'RED')    return 'Urgent';
    if (status === 'ORANGE') return 'À prévoir';
    return 'OK';
  }

  // ── Status & navigation ───────────────────────────────────────────────────

  getStatusBadgeClass(status: string): string { return 'badge badge-' + status; }
  getStatusLabel(status: string): string { return this.statusLabels[status] || status; }

  getStatusPillClass(status: string): string {
    const map: Record<string, string> = {
      DRAFT: 'pill-soft', IN_PROGRESS: 'pill-blue', WAITING_PARTS: 'pill-amber',
      COMPLETED: 'pill-green', INVOICED: 'pill-green', CANCELLED: 'pill-soft',
    };
    return map[status] || 'pill-soft';
  }

  canEditRepairOrder(): boolean {
    if (!this.repairOrder) return false;
    return this.repairOrder.status !== 'INVOICED' && this.repairOrder.status !== 'CANCELLED';
  }

  goToEditRepairOrder(): void {
    if (!this.repairOrder || !this.canEditRepairOrder()) return;
    this.router.navigate(['/repair-orders', this.repairOrder.id, 'edit']);
  }

  // ── Next primary action ───────────────────────────────────────────────────

  getNextActionLabel(): string {
    const s = this.repairOrder?.status;
    if (s === 'DRAFT' || s === 'WAITING_PARTS') return 'Lancer les travaux';
    if (s === 'IN_PROGRESS') return 'Terminer les travaux';
    if (s === 'COMPLETED' && !this.repairOrder?.linkedInvoiceId && this.isOwner) return 'Générer la facture';
    return '';
  }

  runNextAction(): void {
    const s = this.repairOrder?.status;
    if (s === 'DRAFT' || s === 'WAITING_PARTS') { this.updateStatus('IN_PROGRESS'); return; }
    if (s === 'IN_PROGRESS') { this.updateStatus('COMPLETED'); return; }
    if (s === 'COMPLETED' && !this.repairOrder?.linkedInvoiceId && this.isOwner) { this.createInvoice(); return; }
  }

  // ── Signature ─────────────────────────────────────────────────────────────

  openSignatureModal(): void { this.showSignatureModal = true; setTimeout(() => this.initCanvas(), 0); }
  closeSignatureModal(): void { this.showSignatureModal = false; }

  private initCanvas(): void {
    const canvas = this.signatureCanvas?.nativeElement;
    if (!canvas) return;
    const ratio = Math.max(window.devicePixelRatio || 1, 1);
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * ratio; canvas.height = rect.height * ratio;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.scale(ratio, ratio); ctx.lineWidth = 2; ctx.lineCap = 'round'; ctx.strokeStyle = '#111827';
  }

  startDrawing(event: PointerEvent): void { const c = this.signatureCanvas?.nativeElement; const ctx = c?.getContext('2d'); if (!c || !ctx) return; const r = c.getBoundingClientRect(); ctx.beginPath(); ctx.moveTo(event.clientX-r.left,event.clientY-r.top); this.drawing = true; }
  draw(event: PointerEvent): void { if (!this.drawing) return; const c = this.signatureCanvas?.nativeElement; const ctx = c?.getContext('2d'); if (!c || !ctx) return; const r = c.getBoundingClientRect(); ctx.lineTo(event.clientX-r.left,event.clientY-r.top); ctx.stroke(); }
  stopDrawing(): void { this.drawing = false; }
  clearSignature(): void { const c = this.signatureCanvas?.nativeElement; const ctx = c?.getContext('2d'); if (!c || !ctx) return; ctx.clearRect(0,0,c.width,c.height); this.initCanvas(); }

  startWorkWithSignature(): void {
    if (!this.repairOrder || !this.signatureCanvas?.nativeElement) return;
    const signature = this.signatureCanvas.nativeElement.toDataURL('image/png');
    const targetStatus = this.repairOrder.status === 'DRAFT' ? 'IN_PROGRESS' : this.repairOrder.status;
    this.updateStatus(targetStatus, signature);
    this.closeSignatureModal();
  }

  // ── API calls ─────────────────────────────────────────────────────────────

  updateStatus(status: string, clientSignatureDataUrl?: string): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.updatingStatus = true;
    this.repairOrderService.updateStatus(garageId, this.repairOrder.id, status, clientSignatureDataUrl).subscribe({
      next: (updated) => { this.repairOrder = updated; this.updatingStatus = false; this.toastService.success('Statut mis à jour.'); },
      error: () => { this.updatingStatus = false; this.toastService.error('Impossible de modifier le statut.'); }
    });
  }

  // ── Pièce attendue ──
  awaitedPartForm = { awaitedPart: '', partSupplier: '', partExpectedDate: '' };
  editingAwaitedPart = false;
  savingAwaitedPart = false;

  get partIsLate(): boolean {
    const expected = this.repairOrder?.partExpectedDate;
    return !!expected && expected < new Date().toISOString().slice(0, 10);
  }

  editAwaitedPart(): void {
    this.awaitedPartForm = {
      awaitedPart: this.repairOrder?.awaitedPart || '',
      partSupplier: this.repairOrder?.partSupplier || '',
      partExpectedDate: this.repairOrder?.partExpectedDate || '',
    };
    this.editingAwaitedPart = true;
  }

  saveAwaitedPart(): void {
    const garageId = this.authService.getGarageId();
    if (!this.repairOrder || !garageId) return;
    this.savingAwaitedPart = true;
    this.repairOrderService.updateAwaitedPart(garageId, this.repairOrder.id, {
      awaitedPart: this.awaitedPartForm.awaitedPart.trim() || null,
      partSupplier: this.awaitedPartForm.partSupplier.trim() || null,
      partExpectedDate: this.awaitedPartForm.partExpectedDate || null,
    }).subscribe({
      next: (updated) => {
        this.repairOrder = updated;
        this.savingAwaitedPart = false;
        this.editingAwaitedPart = false;
        this.toastService.success('Pièce attendue enregistrée.');
      },
      error: () => { this.savingAwaitedPart = false; this.toastService.error("Impossible d'enregistrer la pièce attendue."); }
    });
  }

  // ── Facturer et encaisser ──
  showBillModal = false;
  readonly billMethods = [
    { value: 'CB', label: 'Carte' },
    { value: 'ESPECES', label: 'Espèces' },
    { value: 'CHEQUE', label: 'Chèque' },
    { value: 'VIREMENT', label: 'Virement' },
  ];

  /** SIRET absent : l'émission serait refusée, on le dit avant de créer la facture. */
  siretMissing = false;
  mediatorMissing = false;

  openBillModal(): void {
    this.showBillModal = true;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.garageService.getGarage(garageId).subscribe({
      next: (garage) => {
        this.siretMissing = !garage.siret;
        this.mediatorMissing = !garage.mediatorName;
      },
      // Sans la fiche atelier, on laisse facturer : l'API contrôle de son côté.
      error: () => { this.siretMissing = false; this.mediatorMissing = false; }
    });
  }
  closeBillModal(): void { if (!this.creatingInvoice) this.showBillModal = false; }

  /**
   * OR terminé → facture émise → règlement du total, en un geste. Une étape refusée (mentions
   * légales manquantes, par exemple) laisse sur la facture déjà créée, avec le message de l'API.
   */
  billAndCollect(paymentMethod: string | null): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingInvoice = true;
    let invoiceId: string | null = null;
    this.invoiceService.createFromRepairOrder(garageId, this.repairOrder.id).pipe(
      switchMap(draft => { invoiceId = draft.id; return this.invoiceService.issueInvoice(garageId, draft.id); }),
      switchMap(issued => paymentMethod && issued.totalTtc > 0
        ? this.invoiceService.applyDeposit(garageId, issued.id, issued.totalTtc, paymentMethod)
        : of(issued))
    ).subscribe({
      next: (invoice) => {
        this.showBillModal = false;
        this.toastService.success(invoice.status === 'PAID'
          ? `Facture ${invoice.invoiceNumber} émise et encaissée.`
          : `Facture ${invoice.invoiceNumber} émise.`);
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: (err) => {
        this.creatingInvoice = false;
        this.showBillModal = false;
        const message = err?.error?.message || err?.error?.error;
        this.toastService.error(invoiceId
          ? (message || 'La facture est créée mais n\'a pas pu être émise ou encaissée.')
          : (message || 'Erreur lors de la création de la facture.'));
        if (invoiceId) this.router.navigate(['/invoices', invoiceId]);
      }
    });
  }

  createInvoice(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingInvoice = true;
    this.invoiceService.createFromRepairOrder(garageId, this.repairOrder.id).subscribe({
      next: (invoice) => { this.toastService.success('Facture générée.'); this.router.navigate(['/invoices', invoice.id]); },
      error: () => { this.creatingInvoice = false; this.toastService.error('Erreur lors de la création de la facture.'); }
    });
  }

  openMessageModal(): void { this.messageText = ''; this.showMessageModal = true; }
  closeMessageModal(): void { this.showMessageModal = false; }

  sendMessage(): void {
    if (!this.repairOrder || !this.messageText.trim()) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingMessage = true;
    this.repairOrderService.sendMessage(garageId, this.repairOrder.id, this.messageText.trim()).subscribe({
      next: () => { this.sendingMessage = false; this.closeMessageModal(); this.toastService.success('Message envoyé au client.'); },
      error: () => { this.sendingMessage = false; this.toastService.error('Erreur lors de l\'envoi du message.'); }
    });
  }

  duplicateRepairOrder(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.duplicating = true;
    this.repairOrderService.duplicateRepairOrder(garageId, this.repairOrder.id).subscribe({
      next: (copy) => { this.toastService.success('OR dupliqué.'); this.router.navigate(['/repair-orders', copy.id]); },
      error: () => { this.duplicating = false; this.toastService.error('Erreur lors de la duplication.'); }
    });
  }

  downloadPdf(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.repairOrderService.downloadPdf(garageId, this.repairOrder.id).subscribe((blob) => {
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url; a.download = `OR-${this.repairOrder!.orderNumber}.pdf`; a.click();
      window.URL.revokeObjectURL(url);
      this.toastService.success('PDF téléchargé.');
    });
  }

  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;
  loadingPreview = false;

  previewPdf(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingPreview = true;
    this.repairOrderService.downloadPdf(garageId, this.repairOrder.id).subscribe({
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

  // ── Display helpers ───────────────────────────────────────────────────────

  get totalHtLines(): number {
    return (this.repairOrder?.lines ?? []).reduce((s, l) => s + (l.totalHt || 0), 0);
  }

  get totalTtcLines(): number {
    return (this.repairOrder?.lines ?? []).reduce((s, l) => s + (l.totalTtc || (l as any).totalPrice || 0), 0);
  }

  get totalTvaLines(): number {
    return this.totalTtcLines - this.totalHtLines;
  }

  formatCurrency(value: number | undefined): string {
    if (value == null) return '—';
    return value.toLocaleString('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' €';
  }

  formatHours(hours: number | undefined): string {
    if (!hours) return '';
    const h = Math.floor(hours);
    const m = Math.round((hours - h) * 60);
    return m > 0 ? `${h}h${String(m).padStart(2, '0')}` : `${h}h`;
  }

  getVehicleTitle(): string {
    const info = this.repairOrder?.vehicleInfo?.trim() || '';
    if (!info) return 'Véhicule';
    const words = info.split(/\s+/);
    return words.slice(0, 2).join(' ');
  }

  getVehicleSubtitle(): string {
    const info = this.repairOrder?.vehicleInfo?.trim() || '';
    const words = info.split(/\s+/);
    return words.length > 2 ? words.slice(2).join(' ') : '';
  }
}
