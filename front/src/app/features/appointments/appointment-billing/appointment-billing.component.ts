import { Component, EventEmitter, Input, OnInit, Output, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, Observable, of, switchMap } from 'rxjs';
import { Appointment } from '../../../core/models/appointment.model';
import { Garage } from '../../../core/models/garage.model';
import { Invoice } from '../../../core/models/invoice.model';
import { Quote } from '../../../core/models/quote.model';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { InvoiceService } from '../../../core/services/invoice.service';
import { QuoteService } from '../../../core/services/quote.service';
import { ModalComponent } from '../../../shared/components/modal/modal.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { appointmentLineDescription, quoteToBill, unitPriceHtFromTtc } from './appointment-billing';

/**
 * Facturer un rendez-vous terminé sans OR : une ligne reprise de la prestation, le montant TTC à
 * confirmer, puis le mode de règlement. Si le client a signé un devis pour ce rendez-vous, c'est le
 * devis qui est facturé.
 */
@Component({
  selector: 'app-appointment-billing',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ModalComponent],
  templateUrl: './appointment-billing.component.html',
  styleUrls: ['./appointment-billing.component.scss', '../../invoices/billing-window.scss']
})
export class AppointmentBillingComponent implements OnInit {
  @Input({ required: true }) appointment!: Appointment;
  @Output() closed = new EventEmitter<void>();

  private authService = inject(AuthService);
  private garageService = inject(GarageService);
  private quoteService = inject(QuoteService);
  private invoiceService = inject(InvoiceService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  readonly methods = [
    { value: 'CB', label: 'Carte' },
    { value: 'ESPECES', label: 'Espèces' },
    { value: 'CHEQUE', label: 'Chèque' },
    { value: 'VIREMENT', label: 'Virement' },
  ];

  loading = true;
  saving = false;
  description = '';
  amountTtc: number | null = null;
  tvaRate = 20;
  siretMissing = false;
  mediatorMissing = false;
  quote: Quote | null = null;

  ngOnInit(): void {
    this.description = appointmentLineDescription(this.appointment);
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    const quoteId = this.appointment.linkedQuoteId;
    // Une information manquante n'empêche pas de facturer : le montant se saisit, l'API contrôle le reste.
    forkJoin({
      garage: this.garageService.getGarage(garageId).pipe(catchError(() => of(null as Garage | null))),
      prices: this.garageService.getCatalogItems(garageId, true).pipe(catchError(() => of([]))),
      quote: quoteId
        ? this.quoteService.getQuote(garageId, quoteId).pipe(catchError(() => of(null as Quote | null)))
        : of(null as Quote | null)
    }).subscribe(({ garage, prices, quote }) => {
      const item = prices.find(p => p.id === this.appointment.serviceId);
      if (garage) {
        this.siretMissing = !garage.siret;
        this.mediatorMissing = !garage.mediatorName;
        this.tvaRate = garage.vatExempt ? 0 : (item?.tvaRate ?? garage.defaultTvaRate ?? 20);
      }
      this.quote = quoteToBill(quote, this.appointment);
      this.amountTtc = item?.priceTtc || null;
      this.loading = false;
    });
  }

  get canBill(): boolean {
    return !this.saving && !this.siretMissing
      && (!!this.quote || (!!this.amountTtc && this.amountTtc > 0 && !!this.description.trim()));
  }

  close(): void {
    if (!this.saving) this.closed.emit();
  }

  /** Facture créée, émise, puis réglée. Une étape refusée laisse sur la facture créée. */
  bill(paymentMethod: string | null): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.canBill) return;
    this.saving = true;
    let invoiceId: string | null = null;
    this.createDraft(garageId).pipe(
      switchMap(draft => { invoiceId = draft.id; return this.invoiceService.issueInvoice(garageId, draft.id); }),
      switchMap(issued => paymentMethod && issued.totalTtc > 0
        ? this.invoiceService.applyDeposit(garageId, issued.id, issued.totalTtc, paymentMethod)
        : of(issued))
    ).subscribe({
      next: (invoice) => {
        this.toastService.success(invoice.status === 'PAID'
          ? `Facture ${invoice.invoiceNumber} émise et encaissée.`
          : `Facture ${invoice.invoiceNumber} émise.`);
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: (err) => {
        this.saving = false;
        this.toastService.error(err?.error?.message || (invoiceId
          ? 'La facture est créée mais n\'a pas pu être émise ou encaissée.'
          : 'Erreur lors de la création de la facture.'));
        if (invoiceId) this.router.navigate(['/invoices', invoiceId]);
      }
    });
  }

  private createDraft(garageId: string): Observable<Invoice> {
    if (this.quote) return this.invoiceService.createFromQuote(garageId, this.quote.id);
    const dueDate = new Date();
    dueDate.setDate(dueDate.getDate() + 30);
    return this.invoiceService.createInvoice(garageId, {
      clientId: this.appointment.clientId!,
      appointmentId: this.appointment.id,
      dueDate: dueDate.toISOString().split('T')[0],
      lines: [{
        description: this.description.trim(),
        quantity: 1,
        unitPriceHt: unitPriceHtFromTtc(this.amountTtc!, this.tvaRate),
        tvaRate: this.tvaRate
      }]
    });
  }
}
