import { Component, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ModalComponent } from '../../../shared/components/modal/modal.component';

@Component({
  selector: 'app-portal-quote-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, SpinnerComponent, ModalComponent],
  templateUrl: './portal-quote-detail.component.html',
  styleUrl: './portal-quote-detail.component.scss'
})
export class PortalQuoteDetailComponent implements OnInit {
  @ViewChild('signatureCanvas') signatureCanvas?: ElementRef<HTMLCanvasElement>;

  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);
  private sanitizer = inject(DomSanitizer);
  private confirmService = inject(ConfirmDialogService);

  quote: any = null;
  loading = true;
  updating = false;
  showSignatureModal = false;
  private drawing = false;

  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Demande envoyée',
    SENT: 'À valider',
    SIGNED: 'Signé',
    ACCEPTED: 'Accepté',
    REFUSED: 'Refusé',
    EXPIRED: 'Expiré',
    CANCELLED: 'Annulé'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) this.loadQuote(id);
  }

  loadQuote(id: string): void {
    this.loading = true;
    this.portalService.getQuote(id).subscribe({
      next: (data) => { this.quote = data; this.loading = false; },
      error: () => { this.loading = false; }
    });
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
    const c = this.signatureCanvas?.nativeElement;
    const ctx = c?.getContext('2d');
    if (!c || !ctx) return;
    const r = c.getBoundingClientRect();
    ctx.beginPath();
    ctx.moveTo(event.clientX - r.left, event.clientY - r.top);
    this.drawing = true;
  }

  draw(event: PointerEvent): void {
    if (!this.drawing) return;
    const c = this.signatureCanvas?.nativeElement;
    const ctx = c?.getContext('2d');
    if (!c || !ctx) return;
    const r = c.getBoundingClientRect();
    ctx.lineTo(event.clientX - r.left, event.clientY - r.top);
    ctx.stroke();
  }

  stopDrawing(): void { this.drawing = false; }

  clearSignature(): void {
    const c = this.signatureCanvas?.nativeElement;
    const ctx = c?.getContext('2d');
    if (!c || !ctx) return;
    ctx.clearRect(0, 0, c.width, c.height);
    this.initCanvas();
  }

  confirmAcceptWithSignature(): void {
    if (!this.signatureCanvas?.nativeElement) return;
    const signature = this.signatureCanvas.nativeElement.toDataURL('image/png');
    this.closeSignatureModal();
    this.submitStatus('ACCEPTED', signature);
  }

  acceptWithoutSignature(): void {
    this.closeSignatureModal();
    this.submitStatus('ACCEPTED');
  }

  /** Raison du refus, facultative : transmise à l'atelier. */
  refusalReason = '';

  async refuseQuote(): Promise<void> {
    if (!await this.confirmService.confirm('Refuser ce devis ?')) return;
    this.submitStatus('REFUSED', undefined, this.refusalReason.trim() || undefined);
  }

  private submitStatus(status: string, signature?: string, refusalReason?: string): void {
    this.updating = true;
    this.portalService.updateQuoteStatus(this.quote.id, status, signature, refusalReason).subscribe({
      next: (data) => { this.quote = data; this.updating = false; },
      error: () => { this.updating = false; }
    });
  }

  downloadPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.portalService.downloadQuotePdf(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Devis-${this.quote.quoteNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
      }
    });
  }

  previewPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.portalService.downloadQuotePdf(id).subscribe({
      next: (blob) => {
        if (this.rawPdfBlobUrl) URL.revokeObjectURL(this.rawPdfBlobUrl);
        this.rawPdfBlobUrl = URL.createObjectURL(blob);
        this.pdfPreviewUrl = this.sanitizer.bypassSecurityTrustResourceUrl(this.rawPdfBlobUrl);
        this.showPdfPreview = true;
      }
    });
  }

  closePdfPreview(): void {
    this.showPdfPreview = false;
    if (this.rawPdfBlobUrl) { URL.revokeObjectURL(this.rawPdfBlobUrl); this.rawPdfBlobUrl = null; }
    this.pdfPreviewUrl = null;
  }
}
