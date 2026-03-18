import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { InvoiceLineRequest } from '../../../core/models/invoice.model';

@Component({
  selector: 'app-invoice-form',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './invoice-form.component.html',
  styleUrl: './invoice-form.component.scss'
})
export class InvoiceFormComponent implements OnInit {
  private router = inject(Router);
  private invoiceService = inject(InvoiceService);
  private authService = inject(AuthService);
  private clientService = inject(ClientService);
  private toastService = inject(ToastService);

  clients: any[] = [];
  clientId = '';
  dueDate = '';
  notes = '';
  lines: InvoiceLineRequest[] = [];
  submitting = false;
  error = '';

  readonly tvaOptions = [
    { label: '20%', value: 20 },
    { label: '10%', value: 10 },
    { label: '5.5%', value: 5.5 },
    { label: '0%', value: 0 }
  ];

  ngOnInit(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => this.clients = data.content || [],
      error: () => {}
    });

    // Set default due date to 30 days from now
    const d = new Date();
    d.setDate(d.getDate() + 30);
    this.dueDate = d.toISOString().split('T')[0];

    // Start with one line
    this.addLine();
  }

  addLine(): void {
    this.lines.push({ description: '', quantity: 1, unitPriceHt: 0, tvaRate: 20 });
  }

  removeLine(index: number): void {
    this.lines.splice(index, 1);
  }

  getLineHt(line: InvoiceLineRequest): number {
    return (line.unitPriceHt || 0) * (line.quantity || 0);
  }

  getLineTtc(line: InvoiceLineRequest): number {
    const ht = this.getLineHt(line);
    return ht + ht * (line.tvaRate || 0) / 100;
  }

  get totalHt(): number {
    return this.lines.reduce((sum, l) => sum + this.getLineHt(l), 0);
  }

  get totalTva(): number {
    return this.lines.reduce((sum, l) => sum + this.getLineHt(l) * (l.tvaRate || 0) / 100, 0);
  }

  get totalTtc(): number {
    return this.totalHt + this.totalTva;
  }

  submit(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || !this.clientId) return;

    this.submitting = true;
    this.error = '';

    this.invoiceService.createInvoice(garageId, {
      clientId: this.clientId,
      dueDate: this.dueDate || undefined,
      notes: this.notes || undefined,
      lines: this.lines.filter(l => l.description)
    }).subscribe({
      next: (invoice) => {
        this.toastService.success('Facture créée.');
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: (err) => {
        this.error = 'Erreur lors de la creation de la facture';
        this.submitting = false;
        this.toastService.error('Erreur lors de la création de la facture.');
      }
    });
  }
}
