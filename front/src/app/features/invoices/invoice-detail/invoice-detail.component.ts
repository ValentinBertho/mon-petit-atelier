import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { switchMap } from 'rxjs';
import { QRCodeComponent } from 'angularx-qrcode';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { Invoice, InvoicePayment, CreditNoteRequest } from '../../../core/models/invoice.model';
import { Garage } from '../../../core/models/garage.model';
import { SpinnerComponent } from '../../../shared/components/spinner/spinner.component';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { BreadcrumbComponent, BreadcrumbItem } from '../../../shared/components/breadcrumb/breadcrumb.component';
import { InternalNotesComponent } from '../../../shared/components/internal-notes/internal-notes.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { MessageTemplateService } from '../../../core/services/message-template.service';
import { PerfEdgeComponent } from '../../../shared/illustrations/perf-edge.component';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { invoiceDeliveryMessage } from '../../../core/models/email-delivery.model';

@Component({
  selector: 'app-invoice-detail',
  standalone: true,
  imports: [
    CommonModule, FormsModule, RouterLink,
    QRCodeComponent,
    SpinnerComponent, ModalComponent, BreadcrumbComponent, InternalNotesComponent,
    PerfEdgeComponent,
  ],
  templateUrl: './invoice-detail.component.html',
  styleUrl: './invoice-detail.component.scss'
})
export class InvoiceDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);
  private garageService = inject(GarageService);
  private toastService = inject(ToastService);
  private messageTemplateService = inject(MessageTemplateService);
  private confirmService = inject(ConfirmDialogService);

  garage: Garage | null = null;
  get siretMissing(): boolean {
    return !!this.garage && (!this.garage.siret || this.garage.siret.trim() === '');
  }

  get messageTemplates(): string[] { return this.messageTemplateService.getTemplates(); }

  invoice: Invoice | null = null;
  loading = true;
  creditNoteId: string | null = null;
  creditNoteNumber: string | null = null;
  showCreditNoteModal = false;
  creatingCreditNote = false;

  // Credit note mode: 'FULL' | 'PARTIAL' | 'FREE'
  creditNoteMode: 'FULL' | 'PARTIAL' | 'FREE' = 'FULL';
  creditNoteNotes = '';
  // FREE mode
  freeDescription = '';
  freeAmountHt: number | null = null;
  freeTvaRate = 20;
  // PARTIAL mode: map of lineId → selected quantity (null = use original qty)
  partialLineSelection: Record<string, { selected: boolean; quantity: number | null }> = {};

  get breadcrumbs(): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [{ label: 'Factures', link: '/invoices' }];
    if (this.invoice) items.push({ label: this.invoice.invoiceNumber || 'Brouillon' });
    return items;
  }
  updatingStatus = false;
  issuingInvoice = false;
  cancellingInvoice = false;
  sendingEmail = false;
  showPaymentModal = false;
  showDepositModal = false;
  showSettleModal = false;
  showMessageModal = false;
  messageText = '';
  sendingMessage = false;
  paymentMethod = 'CB';
  paymentDate = new Date().toISOString().split('T')[0];
  depositAmount: number | null = null;
  paymentToCancel: InvoicePayment | null = null;
  cancelReason = '';
  depositPaymentMethod = 'CB';
  depositPaymentDate: string | null = null;
  paymentMethods = [
    { value: 'CB', label: 'Carte bancaire' },
    { value: 'VIREMENT', label: 'Virement' },
    { value: 'ESPECES', label: 'Espèces' },
    { value: 'CHEQUE', label: 'Chèque' },
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    ISSUED: 'Émise',
    PAID: 'Payée',
    PARTIALLY_PAID: 'Acompte versé',
    OVERDUE: 'En retard',
    CANCELLED: 'Annulée'
  };

  ngOnInit(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getGarage(garageId).subscribe({
      next: (g) => (this.garage = g)
    });

    this.route.paramMap.pipe(
      switchMap(params => {
        const id = params.get('id')!;
        this.loading = true;
        this.invoice = null;
        this.creditNoteId = null;
        this.creditNoteNumber = null;
        return this.invoiceService.getInvoice(garageId, id);
      })
    ).subscribe({
      next: (inv) => {
        this.invoice = inv;
        this.creditNoteId = inv.creditNoteId ?? null;
        this.creditNoteNumber = inv.creditNoteNumber ?? null;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status;
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }

  openMessageModal(): void { this.messageText = ''; this.showMessageModal = true; }
  closeMessageModal(): void { this.showMessageModal = false; }

  sendMessage(): void {
    if (!this.invoice || !this.messageText.trim()) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.sendingMessage = true;
    this.invoiceService.sendMessage(garageId, this.invoice.id, this.messageText.trim()).subscribe({
      next: () => { this.sendingMessage = false; this.closeMessageModal(); this.toastService.success('Message envoyé au client.'); },
      error: () => { this.sendingMessage = false; this.toastService.error('Erreur lors de l\'envoi du message.'); }
    });
  }

  openPaymentModal(): void { this.paymentDate = new Date().toISOString().split('T')[0]; this.showPaymentModal = true; }
  closePaymentModal(): void { this.showPaymentModal = false; }

  openDepositModal(): void { this.depositAmount = null; this.depositPaymentMethod = 'CB'; this.depositPaymentDate = null; this.showDepositModal = true; }
  closeDepositModal(): void { this.showDepositModal = false; }

  openCancelPayment(payment: InvoicePayment): void { this.cancelReason = ''; this.paymentToCancel = payment; }

  confirmCancelPayment(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.invoice || !this.paymentToCancel || !this.cancelReason.trim()) return;
    this.updatingStatus = true;
    this.invoiceService.cancelPayment(garageId, this.invoice.id, this.paymentToCancel.id, this.cancelReason.trim()).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.updatingStatus = false;
        this.paymentToCancel = null;
        this.toastService.success('Règlement annulé. Enregistrez maintenant le bon règlement.');
      },
      error: (err) => {
        this.updatingStatus = false;
        this.toastService.error(err?.error?.message || 'Le règlement n\'a pas pu être annulé.');
      }
    });
  }

  openSettleModal(): void { this.depositPaymentMethod = 'CB'; this.depositPaymentDate = null; this.showSettleModal = true; }
  closeSettleModal(): void { this.showSettleModal = false; }

  confirmSettle(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    // Arrondi au centime : 808,20 - 400 donne 408,20000000000005 en JavaScript, que l'API refuse
    // comme dépassant le reste à payer
    const remaining = Math.round((this.invoice.totalTtc - (this.invoice.depositAmount || 0)) * 100) / 100;
    this.updatingStatus = true;
    this.invoiceService.applyDeposit(garageId, this.invoice.id, remaining, this.depositPaymentMethod).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.updatingStatus = false;
        this.closeSettleModal();
        this.toastService.success('Facture soldée.');
      },
      error: () => { this.updatingStatus = false; this.toastService.error('Erreur lors du solde de la facture.'); }
    });
  }

  confirmDeposit(): void {
    if (!this.invoice || !this.depositAmount) return;
    if (this.depositAmount > this.remainingAmount) {
      this.toastService.error('Le montant de l’acompte ne peut pas dépasser le reste à payer.');
      return;
    }
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.updatingStatus = true;
    this.invoiceService.applyDeposit(garageId, this.invoice.id, this.depositAmount,
        this.depositPaymentMethod, this.depositPaymentDate || undefined).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.updatingStatus = false;
        this.closeDepositModal();
        this.toastService.success(updated.status === 'PAID' ? 'Facture entièrement soldée.' : 'Acompte enregistré.');
      },
      error: () => { this.updatingStatus = false; this.toastService.error('Erreur lors de l\'enregistrement de l\'acompte.'); }
    });
  }

  confirmPayment(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.updatingStatus = true;
    this.closePaymentModal();
    this.invoiceService.updateStatus(garageId, this.invoice.id, 'PAID', {
      paymentMethod: this.paymentMethod,
      paymentDate: this.paymentDate
    }).subscribe({
      next: (updated) => { this.invoice = updated; this.updatingStatus = false; this.toastService.success('Facture marquée comme payée.'); },
      error: () => { this.updatingStatus = false; this.toastService.error('Impossible de modifier le statut.'); }
    });
  }

  updateStatus(status: string): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.updatingStatus = true;
    this.invoiceService.updateStatus(garageId, this.invoice.id, status).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.updatingStatus = false;
        this.toastService.success('Statut mis à jour.');
      },
      error: () => {
        this.updatingStatus = false;
        this.toastService.error('Impossible de modifier le statut.');
      }
    });
  }

  issueWithoutEmail(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.issuingInvoice = true;
    this.invoiceService.issueInvoice(garageId, this.invoice.id, false).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.issuingInvoice = false;
        this.toastService.success('Facture finalisée — ' + updated.invoiceNumber);
      },
      error: () => { this.issuingInvoice = false; this.toastService.error('Erreur lors de la finalisation.'); }
    });
  }

  async cancelDraft(): Promise<void> {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    if (!await this.confirmService.confirm('Annuler définitivement ce brouillon ? Cette action est irréversible.')) return;
    this.cancellingInvoice = true;
    this.invoiceService.cancelInvoice(garageId, this.invoice.id).subscribe({
      next: () => {
        this.cancellingInvoice = false;
        this.toastService.success('Brouillon annulé.');
        this.router.navigate(['/invoices']);
      },
      error: () => { this.cancellingInvoice = false; this.toastService.error('Erreur lors de l\'annulation.'); }
    });
  }

  sendByEmail(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.sendingEmail = true;
    this.invoiceService.sendByEmail(garageId, this.invoice.id).subscribe({
      next: (updated) => {
        this.invoice = updated;
        this.sendingEmail = false;
        const message = invoiceDeliveryMessage(updated.emailDelivery);
        this.toastService[message.level](message.text);
      },
      error: () => {
        this.sendingEmail = false;
        this.toastService.error('Erreur lors de l\'envoi.');
      }
    });
  }

  canTransitionTo(status: string): boolean {
    if (!this.invoice) return false;
    const transitions: Record<string, string[]> = {
      DRAFT: ['ISSUED'],
      ISSUED: ['PAID', 'OVERDUE', 'CANCELLED'],
      OVERDUE: ['PAID', 'CANCELLED']
    };
    return (transitions[this.invoice.status] || []).includes(status);
  }

  get canEmitCreditNote(): boolean {
    if (!this.invoice) return false;
    if (this.creditNoteId) return false;
    if (this.invoice.type === 'CREDIT_NOTE') return false;
    return ['ISSUED', 'PAID', 'PARTIALLY_PAID', 'OVERDUE'].includes(this.invoice.status);
  }

  openCreditNoteModal(): void {
    this.creditNoteMode = 'FULL';
    this.creditNoteNotes = '';
    this.freeDescription = '';
    this.freeAmountHt = null;
    this.freeTvaRate = 20;
    if (this.invoice?.lines) {
      this.partialLineSelection = {};
      this.invoice.lines.forEach(l => {
        this.partialLineSelection[l.id] = { selected: true, quantity: null };
      });
    }
    this.showCreditNoteModal = true;
  }
  closeCreditNoteModal(): void { this.showCreditNoteModal = false; }

  get partialSelectedLines(): Array<{ id: string; description: string; qty: number }> {
    if (!this.invoice?.lines) return [];
    return this.invoice.lines
      .filter(l => this.partialLineSelection[l.id]?.selected)
      .map(l => ({ id: l.id, description: l.description, qty: this.partialLineSelection[l.id]?.quantity ?? Math.abs(l.quantity) }));
  }

  confirmCreateCreditNote(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    let req: CreditNoteRequest | undefined;

    if (this.creditNoteMode === 'FREE') {
      if (!this.freeAmountHt || this.freeAmountHt <= 0) {
        this.toastService.error('Veuillez saisir un montant valide.');
        return;
      }
      req = {
        mode: 'FREE',
        freeDescription: this.freeDescription || 'Avoir',
        freeAmountHt: this.freeAmountHt,
        freeTvaRate: this.freeTvaRate,
        notes: this.creditNoteNotes || undefined
      };
    } else if (this.creditNoteMode === 'PARTIAL') {
      const selected = this.partialSelectedLines;
      if (selected.length === 0) {
        this.toastService.error('Veuillez sélectionner au moins une ligne.');
        return;
      }
      req = {
        mode: 'PARTIAL',
        lines: selected.map(l => ({ originalLineId: l.id, quantity: l.qty })),
        notes: this.creditNoteNotes || undefined
      };
    } else {
      req = { mode: 'FULL', notes: this.creditNoteNotes || undefined };
    }

    this.creatingCreditNote = true;
    this.invoiceService.createCreditNote(garageId, this.invoice.id, req).subscribe({
      next: (creditNote) => {
        this.creatingCreditNote = false;
        this.closeCreditNoteModal();
        this.toastService.success('Avoir ' + creditNote.invoiceNumber + ' créé.');
        this.router.navigate(['/invoices', creditNote.id]);
      },
      error: (err) => {
        this.creatingCreditNote = false;
        const msg = err?.error?.message || 'Erreur lors de la création de l\'avoir.';
        this.toastService.error(msg);
      }
    });
  }

  get remainingAmount(): number {
    if (!this.invoice) return 0;
    // Le serveur calcule le reste depuis le journal des règlements ; on ne retombe sur le cumul
    // d'acompte que pour les réponses antérieures à ce champ.
    if (this.invoice.remainingAmount !== undefined && this.invoice.remainingAmount !== null) {
      return Math.max(0, this.invoice.remainingAmount);
    }
    return Math.max(0, this.invoice.totalTtc - (this.invoice.depositAmount || 0));
  }

  paymentMethodLabel(method?: string): string {
    const labels: Record<string, string> = {
      CB: 'Carte bancaire', VIREMENT: 'Virement', ESPECES: 'Espèces', CHEQUE: 'Chèque'
    };
    return method ? (labels[method] || method) : 'Mode non précisé';
  }

  downloadPdf(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.invoiceService.downloadPdf(garageId, this.invoice.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `Facture-${this.invoice!.invoiceNumber}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        this.toastService.success('PDF téléchargé.');
      },
      error: (err) => {
        console.error('Error downloading PDF:', err);
        this.toastService.error('Erreur lors du téléchargement du PDF.');
      }
    });
  }

  printInvoice(): void {
    window.print();
  }

  showPdfPreview = false;
  pdfPreviewUrl: SafeResourceUrl | null = null;
  private rawPdfBlobUrl: string | null = null;
  loadingPreview = false;

  previewPdf(): void {
    if (!this.invoice) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingPreview = true;
    this.invoiceService.downloadPdf(garageId, this.invoice.id).subscribe({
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

  getGarageInitial(): string {
    return this.garage?.name?.charAt(0).toUpperCase() || '?';
  }

  formatShortDate(dateStr: string): string {
    if (!dateStr) return '';
    const d = new Date(dateStr);
    return d.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  get computedTotalHt(): number {
    return (this.invoice?.lines ?? []).reduce((s, l) => s + (l.totalHt || 0), 0);
  }

  get computedTotalTtc(): number {
    return (this.invoice?.lines ?? []).reduce((s, l) => s + (l.totalTtc || 0), 0);
  }

  get computedTotalTva(): number {
    return this.computedTotalTtc - this.computedTotalHt;
  }

  get computedRemainingAmount(): number {
    return Math.max(0, this.computedTotalTtc - (this.invoice?.depositAmount || 0));
  }

  formatAmount(value: number | null | undefined): string {
    if (value == null) return '0,00';
    return value.toLocaleString('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  formatGrandTotal(): string {
    if (!this.invoice) return '0,00';
    const amount = this.invoice.status === 'PARTIALLY_PAID'
      ? this.computedRemainingAmount
      : this.computedTotalTtc;
    return this.formatAmount(amount);
  }

  formatPaymentMethod(method: string): string {
    const map: Record<string, string> = {
      CB: 'Carte bancaire',
      VIREMENT: 'Virement',
      ESPECES: 'Espèces',
      CHEQUE: 'Chèque',
    };
    return map[method] || method;
  }

  isOverdue(dateStr: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date(new Date().toDateString());
  }

  getStatusPillClass(status: string): string {
    const map: Record<string, string> = {
      DRAFT: 'pill-draft',
      ISSUED: 'pill-issued',
      PAID: 'pill-paid',
      PARTIALLY_PAID: 'pill-partial',
      OVERDUE: 'pill-overdue',
      CANCELLED: 'pill-cancelled',
    };
    return map[status] || '';
  }
}
