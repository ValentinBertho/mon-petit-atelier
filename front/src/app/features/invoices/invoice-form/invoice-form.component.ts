import { CatalogPickerComponent } from '../../../shared/components/catalog-picker/catalog-picker.component';
import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators, FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, switchMap, of, Subject, takeUntil } from 'rxjs';
import { debounceTime } from 'rxjs/operators';
import { InvoiceService } from '../../../core/services/invoice.service';
import { AppointmentService } from '../../../core/services/appointment.service';
import { ClientService } from '../../../core/services/client.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { RepairOrderTemplateService, RepairOrderTemplate } from '../../../core/services/repair-order-template.service';
import { Appointment } from '../../../core/models/appointment.model';
import { Client } from '../../../core/models/client.model';
import { appointmentLineDescription, unitPriceHtFromTtc } from '../../appointments/appointment-billing/appointment-billing';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SearchableSelectComponent, SelectOption } from '../../../shared/components/searchable-select/searchable-select.component';

@Component({
  selector: 'app-invoice-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink, SearchableSelectComponent, CatalogPickerComponent],
  templateUrl: './invoice-form.component.html',
  styleUrl: './invoice-form.component.scss'
})
export class InvoiceFormComponent implements OnInit, OnDestroy {
  private fb = inject(FormBuilder);
  private invoiceService = inject(InvoiceService);
  private clientService = inject(ClientService);
  private garageService = inject(GarageService);
  private templateService = inject(RepairOrderTemplateService);
  private authService = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private appointmentService = inject(AppointmentService);

  /** Rendez-vous terminé que cette facture règle, quand on vient de sa fiche. */
  appointment: Appointment | null = null;
  private toastService = inject(ToastService);

  form!: FormGroup;
  newClientForm!: FormGroup;

  clients: Client[] = [];
  catalogItems: WorkshopCatalogItem[] = [];
  templates: RepairOrderTemplate[] = [];
  selectedTemplateId = '';
  tvaOptions: number[] = [20, 10, 5.5, 0];
  defaultTvaRate = 20;
  saving = false;
  error = '';

  lineTypeLabels = [
    { value: 'PART',  label: 'Pièce' },
    { value: 'LABOR', label: 'M.O.' },
    { value: 'OTHER', label: 'Autre' },
  ];

  clientMode: 'existing' | 'new' = 'existing';
  hasDraft = false;
  private readonly DRAFT_KEY = 'draft_invoice';
  private destroy$ = new Subject<void>();

  get clientOptions(): SelectOption[] {
    return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
  }

  onClientSelected(clientId: string): void {
    this.form.patchValue({ clientId });
  }

  get hasClientIdentified(): boolean {
    return this.clientMode === 'new'
      ? (this.newClientForm.get('firstName')?.value?.length ?? 0) > 0
      : !!this.form.get('clientId')?.value;
  }

  ngOnInit(): void {
    const defaultDueDate = new Date();
    defaultDueDate.setDate(defaultDueDate.getDate() + 30);

    this.form = this.fb.group({
      clientId: [''],
      dueDate: [defaultDueDate.toISOString().split('T')[0]],
      operationCategory: ['MIXED'],
      notes: [''],
      lines: this.fb.array([])
    });

    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName:  ['', [Validators.required, Validators.minLength(2)]],
      phone: [''],
      email: ['', Validators.email]
    });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const appointmentId = this.route.snapshot.queryParamMap.get('appointmentId');
    if (appointmentId) this.startFromAppointment(garageId, appointmentId);

    const saved = appointmentId ? null : localStorage.getItem(this.DRAFT_KEY);
    if (saved) {
      try {
        const data = JSON.parse(saved);
        this.form.patchValue(data);
        this.hasDraft = true;
      } catch { localStorage.removeItem(this.DRAFT_KEY); }
    }

    this.form.valueChanges.pipe(
      debounceTime(2000),
      takeUntil(this.destroy$)
    ).subscribe(() => {
      if (!appointmentId) localStorage.setItem(this.DRAFT_KEY, JSON.stringify(this.form.value));
    });

    this.garageService.getGarage(garageId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (g) => {
        this.defaultTvaRate = g.defaultTvaRate ?? 20;
        this.tvaOptions = g.allowedTvaRates?.length ? g.allowedTvaRates : this.tvaOptions;
      }
    });
    this.garageService.getCatalogItems(garageId).pipe(takeUntil(this.destroy$)).subscribe({ next: (items) => this.catalogItems = items });
    this.templateService.getTemplates(garageId).pipe(takeUntil(this.destroy$)).subscribe({ next: (t) => this.templates = t });
    this.clientService.getClients(garageId, 0, 1000).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => { this.clients = data.content || []; }
    });
  }

  /** Client et prestation du rendez-vous repris ; il reste à compléter les pièces. */
  private startFromAppointment(garageId: string, appointmentId: string): void {
    forkJoin({
      appointment: this.appointmentService.getAppointment(garageId, appointmentId),
      prices: this.garageService.getCatalogItems(garageId, true),
      garage: this.garageService.getGarage(garageId)
    }).pipe(takeUntil(this.destroy$)).subscribe({
      next: ({ appointment, prices, garage }) => {
        this.appointment = appointment;
        this.form.patchValue({ clientId: appointment.clientId });
        const item = prices.find(p => p.id === appointment.serviceId);
        const tvaRate = garage.vatExempt ? 0 : (item?.tvaRate ?? garage.defaultTvaRate ?? 20);
        this.lines.push(this.fb.group({
          description: [appointmentLineDescription(appointment), Validators.required],
          quantity: [1, [Validators.required, Validators.min(0.01)]],
          unitPriceHt: [unitPriceHtFromTtc(item?.priceTtc ?? 0, tvaRate), [Validators.required, Validators.min(0)]],
          tvaRate: [tvaRate, Validators.required],
          lineType: [item?.lineType ?? 'OTHER', Validators.required]
        }));
      },
      error: () => this.toastService.error('Le rendez-vous n\'a pas pu être repris. Vous pouvez saisir la facture à la main.')
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  clearDraft(): void {
    localStorage.removeItem(this.DRAFT_KEY);
    this.hasDraft = false;
    this.form.reset({ dueDate: this.form.get('dueDate')?.value, operationCategory: 'MIXED' });
    while (this.lines.length) this.lines.removeAt(0);
  }

  setClientMode(mode: 'existing' | 'new'): void {
    this.clientMode = mode;
    this.form.patchValue({ clientId: '' });
    if (mode === 'new') this.newClientForm.reset();
  }

  getSelectedClient(): Client | undefined { return this.clients.find(c => c.id === this.form.get('clientId')?.value); }
  clearClient(): void { this.form.patchValue({ clientId: '' }); }

  get lines(): FormArray { return this.form.get('lines') as FormArray; }

  addLine(): void {
    this.lines.push(this.fb.group({
      description: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(0.01)]],
      unitPriceHt: [0, [Validators.required, Validators.min(0)]],
      tvaRate: [this.defaultTvaRate, Validators.required],
      lineType: ['PART', Validators.required]
    }));
  }

  addFromCatalog(item: WorkshopCatalogItem): void {
    this.lines.push(this.fb.group({
      description: [item.name, Validators.required],
      quantity: [1, [Validators.required, Validators.min(0.01)]],
      unitPriceHt: [item.defaultPriceHt ?? 0, [Validators.required, Validators.min(0)]],
      tvaRate: [item.tvaRate ?? this.defaultTvaRate, Validators.required],
      lineType: [item.lineType || 'PART', Validators.required]
    }));
  }

  applyTemplate(): void {
    const tpl = this.templates.find(t => t.id === this.selectedTemplateId);
    if (!tpl) return;
    tpl.lines.forEach(l => this.lines.push(this.fb.group({
      description: [l.description, Validators.required],
      quantity: [l.quantity ?? 1, [Validators.required, Validators.min(0.01)]],
      unitPriceHt: [l.unitPrice ?? 0, [Validators.required, Validators.min(0)]],
      tvaRate: [l.tvaRate ?? this.defaultTvaRate, Validators.required],
      lineType: [l.lineType || 'PART', Validators.required]
    })));
    this.selectedTemplateId = '';
    this.toastService.success(`Template "${tpl.name}" appliqué.`);
  }

  removeLine(index: number): void { this.lines.removeAt(index); }

  getLineHt(index: number): number {
    const l = this.lines.at(index);
    return (l.get('quantity')?.value || 0) * (l.get('unitPriceHt')?.value || 0);
  }

  getLineTtc(index: number): number {
    const ht = this.getLineHt(index);
    return ht * (1 + (this.lines.at(index).get('tvaRate')?.value || 0) / 100);
  }

  getTotalHt(): number { return this.lines.controls.reduce((s, _, i) => s + this.getLineHt(i), 0); }
  getTotalTtc(): number { return this.lines.controls.reduce((s, _, i) => s + this.getLineTtc(i), 0); }
  getTotalTva(): number { return this.getTotalTtc() - this.getTotalHt(); }

  onSubmit(): void {
    if (this.clientMode === 'new' && this.newClientForm.invalid) { this.newClientForm.markAllAsTouched(); return; }
    if (this.clientMode === 'existing' && !this.form.value.clientId) { this.error = 'Veuillez sélectionner un client.'; return; }
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.saving = true;
    this.error = '';

    const clientId$ = this.clientMode === 'new'
      ? this.clientService.createClient(garageId, this.newClientForm.value)
      : of({ id: this.form.value.clientId } as Client);

    clientId$.pipe(
      switchMap((client) => {
        this.form.patchValue({ clientId: client.id });
        return of(null);
      })
    ).subscribe({
      next: () => this.saveInvoice(garageId),
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la création du client.';
        this.toastService.error(this.error);
      }
    });
  }

  private saveInvoice(garageId: string): void {
    const payload = {
      clientId: this.form.value.clientId,
      appointmentId: this.appointment?.id,
      dueDate: this.form.value.dueDate || undefined,
      operationCategory: this.form.value.operationCategory || undefined,
      notes: this.form.value.notes || undefined,
      lines: this.form.value.lines
    };
    this.invoiceService.createInvoice(garageId, payload).subscribe({
      next: (invoice) => {
        if (!this.appointment) localStorage.removeItem(this.DRAFT_KEY);
        this.toastService.success('Facture créée.');
        this.router.navigate(['/invoices', invoice.id]);
      },
      error: (err) => {
        this.saving = false;
        this.error = err.error?.message || 'Erreur lors de la création de la facture.';
        this.toastService.error(this.error);
      }
    });
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
  trackByIndex = (i: number) => i;
}
