import { Component, OnInit, OnDestroy, inject, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { InvoiceService } from '../../../core/services/invoice.service';
import { GarageService } from '../../../core/services/garage.service';
import { AuthService } from '../../../core/services/auth.service';
import { Invoice } from '../../../core/models/invoice.model';
import { BadgeComponent, SpinnerComponent, CardComponent, VideoHelpComponent, ModalComponent } from '../../../shared/components';
import { ToastService } from '../../../shared/components/toast/toast.service';

interface StatusTab {
  label: string;
  value: string;
}

@Component({
  selector: 'app-invoice-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, BadgeComponent, SpinnerComponent, CardComponent, VideoHelpComponent, ModalComponent],
  templateUrl: './invoice-list.component.html',
  styleUrl: './invoice-list.component.scss'
})
export class InvoiceListComponent implements OnInit, OnDestroy {
  private invoiceService = inject(InvoiceService);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  readonly isBikeWorkshop = this.authService.isBikeWorkshop();
  private toastService = inject(ToastService);
  private router = inject(Router);

  invoices: Invoice[] = [];
  loading = true;
  page = 0;
  size = 20;
  totalPages = 0;
  totalElements = 0;
  activeFilter = 'ALL';
  searchQuery = '';
  exportFrom = '';
  exportTo = '';

  // ── CRM split-view ────────────────────────────────────────────────────────
  selectedInvoice: Invoice | null = null;
  isDesktop = false;

  statusTabs: StatusTab[] = [
    { label: 'Toutes', value: 'ALL' },
    { label: 'Brouillon', value: 'DRAFT' },
    { label: 'Émise', value: 'ISSUED' },
    { label: 'Acompte versé', value: 'PARTIALLY_PAID' },
    { label: 'Payée', value: 'PAID' },
    { label: 'En retard', value: 'OVERDUE' },
    { label: 'Annulée', value: 'CANCELLED' }
  ];

  readonly statusLabels: Record<string, string> = {
    DRAFT: 'Brouillon',
    ISSUED: 'Émise',
    PARTIALLY_PAID: 'Acompte versé',
    PAID: 'Payée',
    OVERDUE: 'En retard',
    CANCELLED: 'Annulée'
  };

  ngOnInit(): void {
    this.checkViewport();
    this.loadInvoices();
  }

  ngOnDestroy(): void {}

  @HostListener('window:resize')
  checkViewport(): void {
    this.isDesktop = window.innerWidth >= 1024;
    if (!this.isDesktop) this.selectedInvoice = null;
  }

  selectInvoice(inv: Invoice): void {
    if (!this.isDesktop) {
      this.router.navigate(['/invoices', inv.id]);
      return;
    }
    this.selectedInvoice = this.selectedInvoice?.id === inv.id ? null : inv;
  }

  closeRail(): void {
    this.selectedInvoice = null;
  }

  loadInvoices(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loading = true;
    this.invoiceService.getInvoices(garageId, this.page, this.size).subscribe({
      next: (data) => {
        this.invoices = data.content || [];
        this.totalPages = data.totalPages || 0;
        this.totalElements = data.totalElements || 0;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  get filteredInvoices(): Invoice[] {
    let result = this.invoices;
    if (this.activeFilter === 'ALL') {
      result = result.filter(inv => inv.status !== 'CANCELLED');
    } else {
      result = result.filter(inv => inv.status === this.activeFilter);
    }
    if (this.searchQuery.trim()) {
      const query = this.searchQuery.toLowerCase().trim();
      result = result.filter(inv =>
        inv.invoiceNumber?.toLowerCase().includes(query) ||
        inv.clientFullName?.toLowerCase().includes(query)
      );
    }
    return result;
  }

  setFilter(status: string): void {
    this.activeFilter = status;
  }

  /** Même périmètre que l'onglet « Tous » (annulés exclus) quand toute la liste tient sur une page. */
  get headerCount(): number {
    return this.totalPages <= 1 ? this.getFilterCount('ALL') : this.totalElements;
  }

  getFilterCount(status: string): number {
    if (status === 'ALL') return this.invoices.filter(inv => inv.status !== 'CANCELLED').length;
    return this.invoices.filter(inv => inv.status === status).length;
  }

  goToPage(p: number): void {
    if (p < 0 || p >= this.totalPages) return;
    this.page = p;
    this.loadInvoices();
  }

  get pages(): number[] {
    const result: number[] = [];
    const start = Math.max(0, this.page - 2);
    const end = Math.min(this.totalPages - 1, this.page + 2);
    for (let i = start; i <= end; i++) {
      result.push(i);
    }
    return result;
  }

  getOverdueDays(invoice: Invoice): number {
    if (!invoice.dueDate) return 0;
    const due = new Date(invoice.dueDate);
    const now = new Date();
    const diff = Math.floor((now.getTime() - due.getTime()) / (1000 * 60 * 60 * 24));
    return diff > 0 ? diff : 0;
  }

  getStatusBadgeClass(status: string): string {
    return 'badge badge-' + status.toLowerCase().replace('_', '-');
  }

  getStatusLabel(status: string): string {
    return this.statusLabels[status] || status;
  }



  exportJournal(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.invoiceService.exportSalesJournal(garageId, this.exportFrom || undefined, this.exportTo || undefined).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'journal-ventes.csv';
        a.click();
        window.URL.revokeObjectURL(url);
        this.toastService.success('Export comptable généré');
      },
      error: () => this.toastService.error('Erreur export comptable')
    });
  }

  exportFec(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    if (!this.exportFrom || !this.exportTo) {
      this.toastService.error('Sélectionnez une période pour l\'export FEC');
      return;
    }
    this.garageService.exportFec(garageId, this.exportFrom, this.exportTo).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `FEC_${this.exportTo.replace(/-/g, '')}.txt`;
        a.click();
        window.URL.revokeObjectURL(url);
        this.toastService.success('Export FEC généré');
      },
      error: () => this.toastService.error('Erreur lors de l\'export FEC')
    });
  }

  payingInvoiceId: string | null = null;
  savingPayment = false;
  paymentMethod = 'CB';
  paymentDate = '';
  readonly paymentMethods = [
    { value: 'CB', label: 'Carte bancaire' },
    { value: 'VIREMENT', label: 'Virement' },
    { value: 'ESPECES', label: 'Espèces' },
    { value: 'CHEQUE', label: 'Chèque' },
  ];

  openPaymentModal(id: string): void {
    this.payingInvoiceId = id;
    this.paymentMethod = 'CB';
    this.paymentDate = new Date().toISOString().split('T')[0];
  }

  closePaymentModal(): void { this.payingInvoiceId = null; }

  confirmPayment(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.payingInvoiceId) return;
    this.savingPayment = true;
    this.invoiceService.updateStatus(garageId, this.payingInvoiceId, 'PAID', {
      paymentMethod: this.paymentMethod,
      paymentDate: this.paymentDate
    }).subscribe({
      next: () => {
        this.savingPayment = false;
        this.closePaymentModal();
        this.toastService.success('Paiement enregistré, facture soldée');
        this.loadInvoices();
      },
      error: () => {
        this.savingPayment = false;
        this.toastService.error("Erreur lors de l'enregistrement du paiement");
      }
    });
  }

  updateStatus(id: string, status: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const statusMessages: Record<string, string> = {
      'ISSUED': 'Facture émise 📄',
      'CANCELLED': 'Facture annulée'
    };

    this.invoiceService.updateStatus(garageId, id, status).subscribe({
      next: () => {
        this.toastService.success(statusMessages[status] || 'Statut mis à jour');
        this.loadInvoices();
      },
      error: () => {
        this.toastService.error('Erreur lors de la mise à jour du statut');
      }
    });
  }
}
