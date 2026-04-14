import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, ActivatedRoute } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { ClientPortalService } from '../../../core/services/client-portal.service';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';

@Component({
  selector: 'app-portal-invoice-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, SpinnerComponent],
  templateUrl: './portal-invoice-detail.component.html',
  styleUrl: './portal-invoice-detail.component.scss'
})
export class PortalInvoiceDetailComponent implements OnInit {
  private portalService = inject(ClientPortalService);
  private route = inject(ActivatedRoute);
  private sanitizer = inject(DomSanitizer);

  invoice: any = null;
  loading = true;

  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    ISSUED: 'Émise',
    PAID: 'Payée',
    PARTIALLY_PAID: 'Acompte versé',
    OVERDUE: 'En retard',
    CANCELLED: 'Annulée'
  };

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) this.loadInvoice(id);
  }

  loadInvoice(id: string): void {
    this.loading = true;
    this.portalService.getInvoice(id).subscribe({
      next: (data) => { this.invoice = data; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  downloadPdf(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.portalService.downloadInvoicePdf(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Facture-${this.invoice.invoiceNumber}.pdf`;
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
    this.portalService.downloadInvoicePdf(id).subscribe({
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
