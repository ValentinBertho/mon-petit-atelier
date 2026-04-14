import { Component, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { RepairOrderService } from '../../../core/services/repair-order.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { RepairOrder } from '../../../core/models/repair-order.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';

@Component({
  selector: 'app-repair-order-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, ModalComponent, BreadcrumbComponent, InternalNotesComponent],
  templateUrl: './repair-order-detail.component.html',
  styleUrl: './repair-order-detail.component.scss'
})
export class RepairOrderDetailComponent implements OnInit {
  @ViewChild('signatureCanvas') signatureCanvas?: ElementRef<HTMLCanvasElement>;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private repairOrderService = inject(RepairOrderService);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private messageTemplateService = inject(MessageTemplateService);

  get messageTemplates(): string[] { return this.messageTemplateService.getTemplates(); }

  repairOrder: RepairOrder | null = null;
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
  messageText = '';
  sendingMessage = false;
  private drawing = false;

  readonly statusLabels: Record<string, string> = { DRAFT: 'Brouillon', IN_PROGRESS: 'En cours', WAITING_PARTS: 'Attente pièces', COMPLETED: 'Terminé', INVOICED: 'Facturé', CANCELLED: 'Annulé' };

  cancelRepairOrder(): void {
    if (!confirm('Annuler cet ordre de réparation ? Il sera masqué de la liste principale.')) return;
    this.updateStatus('CANCELLED');
  }

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const id = params.get('id');
      const garageId = this.authService.getGarageId();
      if (!id || !garageId) return;
      this.loading = true;
      this.repairOrder = null;
      this.repairOrderService.getRepairOrder(garageId, id).subscribe({
        next: (ro) => { this.repairOrder = ro; this.loading = false; },
        error: () => this.loading = false
      });
    });
  }

  getStatusBadgeClass(status: string): string { return 'badge badge-' + status; }
  getStatusLabel(status: string): string { return this.statusLabels[status] || status; }

  canEditRepairOrder(): boolean {
    if (!this.repairOrder) return false;
    return this.repairOrder.status !== 'INVOICED' && this.repairOrder.status !== 'CANCELLED';
  }

  goToEditRepairOrder(): void {
    if (!this.repairOrder || !this.canEditRepairOrder()) return;
    this.router.navigate(['/repair-orders', this.repairOrder.id, 'edit']);
  }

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

  createInvoice(): void {
    if (!this.repairOrder) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.creatingInvoice = true;
    this.invoiceService.createFromRepairOrder(garageId, this.repairOrder.id).subscribe({ next: (invoice) => { this.toastService.success('Facture générée.'); this.router.navigate(['/invoices', invoice.id]); }, error: () => { this.creatingInvoice = false; this.toastService.error('Erreur lors de la création de la facture.'); } });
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
}
