import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { QuoteService } from '../../../core/services/quote.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';

@Component({
  selector: 'app-quote-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './quote-form.component.html',
  styleUrl: './quote-form.component.scss'
})
export class QuoteFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private quoteService = inject(QuoteService);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  form!: FormGroup;
  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  saving = false;
  error = '';
  quoteId: string | null = null;
  isEditMode = false;
  lineTypes = ['PART', 'LABOR', 'OTHER'];

  ngOnInit(): void {
    // Check if we're in edit mode
    this.quoteId = this.route.snapshot.paramMap.get('id');
    this.isEditMode = !!this.quoteId;

    // Default valid until 30 days from now
    const defaultValidUntil = new Date();
    defaultValidUntil.setDate(defaultValidUntil.getDate() + 30);

    this.form = this.fb.group({
      clientId: ['', Validators.required],
      vehicleId: [''],
      validUntil: [defaultValidUntil.toISOString().split('T')[0]],
      notes: [''],
      lines: this.fb.array([])
    });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => {
        this.clients = data.content || [];

        // Load quote data if editing
        if (this.isEditMode && this.quoteId) {
          this.loadQuoteData(garageId, this.quoteId);
        }
      }
    });
  }

  private loadQuoteData(garageId: string, quoteId: string): void {
    this.quoteService.getQuote(garageId, quoteId).subscribe({
      next: (quote) => {
        // Patch form with quote data
        this.form.patchValue({
          clientId: quote.clientId,
          vehicleId: quote.vehicleId || '',
          validUntil: quote.validUntil?.split('T')[0] || '',
          notes: quote.notes || ''
        });

        // Load vehicles for the client
        if (quote.clientId) {
          this.vehicleService.getByClient(garageId, quote.clientId).subscribe({
            next: (vehicles) => this.vehicles = vehicles
          });
        }

        // Load existing lines
        if (quote.lines && quote.lines.length > 0) {
          quote.lines.forEach(line => {
            this.lines.push(this.fb.group({
              description: [line.description || '', Validators.required],
              quantity: [line.quantity || 1, [Validators.required, Validators.min(1)]],
              unitPriceHt: [line.unitPriceHt || 0, [Validators.required, Validators.min(0)]],
              tvaRate: [line.tvaRate || 20, Validators.required],
              lineType: [line.lineType || 'PART', Validators.required]
            }));
          });
        }
      },
      error: (err) => {
        this.error = 'Erreur lors du chargement du devis';
      }
    });
  }

  get lines(): FormArray {
    return this.form.get('lines') as FormArray;
  }

  getSelectedClientName(): string {
    const clientId = this.form.get('clientId')?.value;
    const c = this.clients.find(x => x.id === clientId);
    return c ? `${c.firstName} ${c.lastName}` : '-';
  }

  getSelectedVehicleName(): string {
    const vehicleId = this.form.get('vehicleId')?.value;
    const v = this.vehicles.find(x => x.id === vehicleId);
    return v ? `${v.registrationNumber} - ${v.brand} ${v.model}` : '-';
  }

  onClientChange(): void {
    const clientId = this.form.get('clientId')?.value;
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) {
      this.vehicles = [];
      return;
    }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (vehicles) => this.vehicles = vehicles
    });
  }

  addLine(): void {
    this.lines.push(this.fb.group({
      description: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(1)]],
      unitPriceHt: [0, [Validators.required, Validators.min(0)]],
      tvaRate: [20, Validators.required],
      lineType: ['PART', Validators.required]
    }));
  }

  removeLine(index: number): void {
    this.lines.removeAt(index);
  }

  getLineHt(index: number): number {
    const line = this.lines.at(index);
    return (line.get('quantity')?.value || 0) * (line.get('unitPriceHt')?.value || 0);
  }

  getLineTtc(index: number): number {
    const ht = this.getLineHt(index);
    const tva = this.lines.at(index).get('tvaRate')?.value || 0;
    return ht * (1 + tva / 100);
  }

  getTotalHt(): number {
    let total = 0;
    for (let i = 0; i < this.lines.length; i++) {
      total += this.getLineHt(i);
    }
    return total;
  }

  getTotalTva(): number {
    return this.getTotalTtc() - this.getTotalHt();
  }

  getTotalTtc(): number {
    let total = 0;
    for (let i = 0; i < this.lines.length; i++) {
      total += this.getLineTtc(i);
    }
    return total;
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.saving = true;
    this.error = '';

    if (this.isEditMode && this.quoteId) {
      this.quoteService.updateQuote(garageId, this.quoteId, this.form.value).subscribe({
        next: (quote) => {
          this.router.navigate(['/quotes', quote.id]);
        },
        error: (err) => {
          this.saving = false;
          this.error = err.error?.message || 'Une erreur est survenue.';
        }
      });
      return;
    }

    this.quoteService.createQuote(garageId, this.form.value).subscribe({
      next: () => {
        this.router.navigate(['/quotes']);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
      }
    });
  }
}
