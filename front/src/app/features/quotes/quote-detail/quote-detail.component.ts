import { Component, ElementRef, HostListener, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { QuoteService } from '../../../core/services/quote.service';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { AuthService } from '../../../core/services/auth.service';
import { Quote } from '../../../core/models/quote.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { quoteDeliveryMessage } from '../../../core/models/email-delivery.model';

@Component({
  selector: 'app-quote-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, ModalComponent, BreadcrumbComponent, InternalNotesComponent],
  templateUrl: './quote-detail.component.html',
  styleUrl: './quote-detail.component.scss'
})
export class QuoteDetailComponent implements OnInit {
  @ViewChild('signatureCanvas') signatureCanvas?: ElementRef<HTMLCanvasElement>;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private quoteService = inject(QuoteService);
  private repairOrderService = inject(RepairOrderService);
  private authService = inject(AuthService);
  readonly isOwner = this.authService.isGarageOwner();
  private toastService = inject(ToastService);
  private messageTemplateService = inject(MessageTemplateService);
  private confirmService = inject(ConfirmDialogService);

  get messageTemplates(): string[] { return this.messageTemplateService.getTemplates(); }

  quote: Quote | null = null;
  loading = true;

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Devis', link: '/quotes' }];
    if (this.quote) items.push({ label: this.quote.quoteNumber });
    return items;
  }
  updatingStatus = false;
  sendingEmail = false;
  creatingRepairOrder = false;

  duplicatingQuote = false;
  showSignatureModal = false;
  showMessageModal = false;
  showMoreActions = false;
  messageText = '';
  sendingMessage = false;
  private drawing = false;

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as HTMLElement;
    if (!target.closest('.qd-more-menu')) this.showMoreActions = false;
  }

  readonly statusLabels: Record<string, string> = { DRAFT: 'Brouillon', SENT: 'Envoyé', ACCEPTED: 'Accepté', REFUSED: 'Refusé', EXPIRED: 'Expiré', CANCELLED: 'Annulé' };

  async cancelQuote(): Promise<void> {
    if (!await this.confirmService.confirm('Annuler ce devis ? Il sera masqué de la liste principale.')) return;
    this.updateStatus('CANCELLED');
  }

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const id = params.get('id');
      const garageId = this.authService.getGarageId();
      if (!id || !garageId) return;
      this.loading = true;
      this.quote = null;
      this.quoteService.getQuote(garageId, id).subscribe({
        next: (q) => { this.quote = q; this.loading = false; },
        error: () => this.loading = false
      });
    });
  }

  getStatusBadgeClass(status: string): string { return 'badge badge-' + status; }
  getStatusLabel(status: string): string { return this.statusLabels[status] || status; }

  getStatusPillClass(status: string): string {
    const map: Record<string, string> = {
      DRAFT: 'pill-soft', SENT: 'pill-amber', ACCEPTED: 'pill-green',
      REFUSED: 'pill-red', EXPIRED: 'pill-red', CANCELLED: 'pill-red',
    };
    return map[status] || 'pill-soft';
  }

  get computedTotalHt(): number {
    return (this.quote?.lines ?? []).reduce((s, l) => s + (l.totalHt || 0), 0);
  }

  get computedTotalTtc(): number {
    return (this.quote?.lines ?? []).reduce((s, l) => s + (l.totalTtc || 0), 0);
  }

  get computedTotalTva(): number {
    return this.computedTotalTtc - this.computedTotalHt;
  }

  canEditQuote(): boolean {
    return !!this.quote && this.quote.status === 'DRAFT';
  }

  goToEditQuote(): void {
    if (!this.quote || !this.canEditQuote()) return;
    this.router.navigate(['/quotes', this.quote.id, 'edit']);
  }

  openSignatureModal(): void {
    this.showSignatureModal = true;
    setTimeout(() => this.initCanvas(), 0);
  }

  closeSignatureModal(): void { this.showSignatureModal = false; }

  private initCanvas(): void {
    const canvas = this.signatureCanvas?.nativeElement;
    if (!canvas) return;
    const ratio = Math.max(window.devicePixelRatio || 1, 1);
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * ratio;
    canvas.height = rect.height * ratio;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.scale(ratio, ratio);
    ctx.lineWidth = 2;
    ctx.lineCap = 'round';
    ctx.strokeStyle = '#111827';
  }

  startDrawing(event: PointerEvent): void {
    const canvas = this.signatureCanvas?.nativeElement;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    const rect = canvas.getBoundingClientRect();
    ctx.beginPath();
    ctx.moveTo(event.clientX - rect.left, event.clientY - rect.top);
    this.drawing = true;
  }

  draw(event: PointerEvent): void {
    if (!this.drawing) return;
    const canvas = this.signatureCanvas?.nativeElement;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    const rect = canvas.getBoundingClientRect();
    ctx.lineTo(event.clientX - rect.left, event.clientY - rect.top);
    ctx.stroke();
  }

  stopDrawing(): void { this.drawing = false; }

  clearSignature(): void {
    const canvas = this.signatureCanvas?.nativeElement;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    this.initCanvas();
  }

  confirmQuoteWithSignature(): void {
    if (!this.quote || !this.signatureCanvas?.nativeElement) return;
    const signature = this.signatureCanvas.nativeElement.toDataURL('image/png');
    this.updateStatus('ACCEPTED', signature);
    this.closeSignatureModal();
  }

  updateStatus(status: string, clientSignatureDataUrl?: string): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.updatingStatus = true;
    this.quoteService.updateStatus(garageId, this.quote.id, status, clientSignatureDataUrl).subscribe({
      next: (updated) => { this.quote = updated; this.updatingStatus = false; this.toastService.success('Statut du devis mis à jour.'); },
      error: () => { this.updatingStatus = false; this.toastService.error('Impossible de modifier le statut.'); }
    });
  }

  sendByEmail(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingEmail = true;
    this.quoteService.sendByEmail(garageId, this.quote.id).subscribe({ next: (updated) => { this.quote = updated; this.sendingEmail = false; const message = quoteDeliveryMessage(updated.emailDelivery); this.toastService[message.level](message.text); }, error: () => { this.sendingEmail = false; this.toastService.error('Erreur lors de l\'envoi.'); } });
  }

  createRepairOrder(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingRepairOrder = true;
    this.repairOrderService.createFromQuote(garageId, this.quote.id).subscribe({ next: (repairOrder) => this.router.navigate(['/repair-orders', repairOrder.id]), error: () => this.creatingRepairOrder = false });
  }

  revisingQuote = false;

  get canRevise(): boolean {
    return !!this.quote && ['SENT', 'REFUSED', 'EXPIRED'].includes(this.quote.status);
  }

  async reviseQuote(): Promise<void> {
    const garageId = this.authService.getGarageId();
    if (!this.quote || !garageId) return;
    const confirmed = await this.confirmService.confirm({
      title: 'Réviser ce devis ?',
      message: `Un nouveau devis est créé en brouillon avec les mêmes lignes. Le devis ${this.quote.quoteNumber} est annulé : le client ne pourra plus l'accepter.`,
      confirmLabel: 'Réviser',
    });
    if (!confirmed) return;
    this.revisingQuote = true;
    this.quoteService.reviseQuote(garageId, this.quote.id).subscribe({
      next: (revision) => {
        this.revisingQuote = false;
        this.toastService.success('Révision créée. Modifiez-la puis envoyez-la au client.');
        this.router.navigate(['/quotes', revision.id, 'edit']);
      },
      error: (err) => {
        this.revisingQuote = false;
        this.toastService.error(err?.error?.message || 'Impossible de réviser ce devis.');
      }
    });
  }

  duplicateQuote(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.duplicatingQuote = true;
    this.quoteService.duplicateQuote(garageId, this.quote.id).subscribe({
      next: (newQuote) => {
        this.duplicatingQuote = false;
        this.toastService.success('Devis dupliqué avec succès.');
        this.router.navigate(['/quotes', newQuote.id]);
      },
      error: () => { this.duplicatingQuote = false; this.toastService.error('Erreur lors de la duplication.'); }
    });
  }

  openMessageModal(): void { this.messageText = ''; this.showMessageModal = true; }
  closeMessageModal(): void { this.showMessageModal = false; }

  sendMessage(): void {
    if (!this.quote || !this.messageText.trim()) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingMessage = true;
    this.quoteService.sendMessage(garageId, this.quote.id, this.messageText.trim()).subscribe({
      next: () => { this.sendingMessage = false; this.closeMessageModal(); this.toastService.success('Message envoyé au client.'); },
      error: () => { this.sendingMessage = false; this.toastService.error('Erreur lors de l\'envoi du message.'); }
    });
  }

  downloadPdf(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.quoteService.downloadPdf(garageId, this.quote.id).subscribe((blob) => {
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url; a.download = `Devis-${this.quote!.quoteNumber}.pdf`; a.click();
      window.URL.revokeObjectURL(url);
      this.toastService.success('PDF téléchargé.');
    }, () => this.toastService.error('Erreur lors du téléchargement.'));
  }

  // PDF inline preview
  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;
  loadingPreview = false;

  previewPdf(): void {
    if (!this.quote) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingPreview = true;
    this.quoteService.downloadPdf(garageId, this.quote.id).subscribe({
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
