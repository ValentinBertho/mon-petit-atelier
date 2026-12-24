import { CatalogPickerComponent } from '../../../shared/components/catalog-picker/catalog-picker.component';
import { Component, OnInit, OnDestroy, inject, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators, FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { switchMap, of, Subject, takeUntil } from 'rxjs';
import { debounceTime } from 'rxjs/operators';
import { QuoteService } from '../../../core/services/quote.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { RepairOrderTemplateService, RepairOrderTemplate } from '../../../core/services/repair-order-template.service';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { WorkshopCatalogItem } from '../../../core/models/garage.model';
import { ClientMatch } from '../../../core/models/counter-intake.model';
import { KnownClientsComponent } from '../../../shared/components/known-clients/known-clients.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SearchableSelectComponent, SelectOption } from '../../../shared/components/searchable-select/searchable-select.component';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';
import { BIKE_TYPES, bikeIdentificationValidator, newVehiclePayload, vehicleIdentifier } from '../../../core/models/bike-types';

@Component({
  selector: 'app-quote-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink, SearchableSelectComponent, KnownClientsComponent, CatalogPickerComponent, CarSideComponent],
  templateUrl: './quote-form.component.html',
  styleUrl: './quote-form.component.scss'
})
export class QuoteFormComponent implements OnInit, OnDestroy {
  private fb = inject(FormBuilder);
  private quoteService = inject(QuoteService);
  private clientService = inject(ClientService);
  private vehicleService = inject(VehicleService);
  private garageService = inject(GarageService);
  private templateService = inject(RepairOrderTemplateService);
  private authService = inject(AuthService);
  /** Atelier vélo : le nouveau véhicule est un vélo (type, marque, n° de série), sans plaque. */
  readonly isBike = this.authService.isBikeWorkshop();
  readonly bikeTypes = BIKE_TYPES;
  readonly vehicleIdentifier = vehicleIdentifier;
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private toastService = inject(ToastService);

  @ViewChild(KnownClientsComponent, { static: true }) knownClients!: KnownClientsComponent;

  form!: FormGroup;
  newClientForm!: FormGroup;
  newVehicleForm!: FormGroup;

  clients: Client[] = [];
  vehicles: Vehicle[] = [];
  catalogItems: WorkshopCatalogItem[] = [];
  templates: RepairOrderTemplate[] = [];
  selectedTemplateId = '';
  tvaOptions: number[] = [20, 10, 5.5, 0];
  defaultTvaRate = 20;
  showQuoteAdvanced = false;
  saving = false;
  error = '';
  quoteId: string | null = null;
  isEditMode = false;
  /** Demande du client, notée au comptoir ou envoyée depuis son espace : utile pour choisir les lignes. */
  clientRequest = '';
  lineTypes = ['PART', 'LABOR', 'OTHER'];
  lineTypeLabels = [
    { value: 'PART',  label: 'Pièce' },
    { value: 'LABOR', label: 'M.O.' },
    { value: 'OTHER', label: 'Autre' },
  ];
  hasDraft = false;
  private readonly DRAFT_KEY = 'draft_quote';
  private destroy$ = new Subject<void>();

  /** 'existing' = select from list, 'new' = inline creation */
  clientMode: 'existing' | 'new' = 'existing';
  /** 'none' = no vehicle, 'existing' = select, 'new' = inline creation */
  vehicleMode: 'none' | 'existing' | 'new' = 'none';

  get clientOptions(): SelectOption[] {
    return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
  }

  onClientSelected(clientId: string): void {
    this.form.patchValue({ clientId });
    this.onClientChange();
  }

  fuelTypes = ['ESSENCE', 'DIESEL', 'HYBRIDE', 'ELECTRIQUE', 'GPL', 'AUTRE'];

  get hasClientIdentified(): boolean {
    return this.clientMode === 'new'
      ? (this.newClientForm.get('firstName')?.value?.length ?? 0) > 0
      : !!this.form.get('clientId')?.value;
  }

  ngOnInit(): void {
    this.quoteId = this.route.snapshot.paramMap.get('id');
    this.isEditMode = !!this.quoteId;
    const defaultValidUntil = new Date();
    defaultValidUntil.setDate(defaultValidUntil.getDate() + 30);

    this.form = this.fb.group({ clientId: [''], vehicleId: [''], validUntil: [defaultValidUntil.toISOString().split('T')[0]], notes: [''], lines: this.fb.array([]) });

    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName: ['', [Validators.required, Validators.minLength(2)]],
      phone: [''],
      email: ['', Validators.email]
    });

    this.newVehicleForm = this.fb.group({
      registrationNumber: ['', this.isBike ? [] : Validators.required],
      serialNumber: [''],
      bikeType: [''],
      brand: [''],
      model: [''],
      year: [null],
      fuelType: ['']
    }, { validators: this.isBike ? [bikeIdentificationValidator as any] : [] });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    if (!this.isEditMode) {
      const saved = localStorage.getItem(this.DRAFT_KEY);
      if (saved) {
        try {
          const data = JSON.parse(saved);
          this.form.patchValue(data);
          this.hasDraft = true;
        } catch { localStorage.removeItem(this.DRAFT_KEY); }
      }
    }

    this.form.valueChanges.pipe(
      debounceTime(2000),
      takeUntil(this.destroy$)
    ).subscribe(() => {
      if (!this.isEditMode) {
        localStorage.setItem(this.DRAFT_KEY, JSON.stringify(this.form.value));
      }
    });

    this.garageService.getGarage(garageId).pipe(takeUntil(this.destroy$)).subscribe({ next: (garage) => { this.defaultTvaRate = garage.defaultTvaRate ?? 20; this.tvaOptions = garage.allowedTvaRates?.length ? garage.allowedTvaRates : this.tvaOptions; } });
    this.garageService.getCatalogItems(garageId).pipe(takeUntil(this.destroy$)).subscribe({ next: (items) => this.catalogItems = items });
    this.templateService.getTemplates(garageId).pipe(takeUntil(this.destroy$)).subscribe({ next: (t) => this.templates = t });

    this.clientService.getClients(garageId, 0, 1000).pipe(takeUntil(this.destroy$)).subscribe({
      next: (data) => {
        this.clients = data.content || [];
        if (this.isEditMode && this.quoteId) this.loadQuoteData(garageId, this.quoteId);
        // Depuis la fiche client (« Nouveau devis ») : client déjà choisi
        const presetClientId = this.route.snapshot.queryParamMap.get('clientId');
        if (!this.isEditMode && presetClientId && this.clients.some(c => c.id === presetClientId)) {
          this.clientMode = 'existing';
          this.onClientSelected(presetClientId);
        }
      }
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  clearDraft(): void {
    localStorage.removeItem(this.DRAFT_KEY);
    this.hasDraft = false;
    this.form.reset({ validUntil: this.form.get('validUntil')?.value });
    while (this.lines.length) this.lines.removeAt(0);
  }

  private loadQuoteData(garageId: string, quoteId: string): void {
    this.quoteService.getQuote(garageId, quoteId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (quote) => {
        this.clientRequest = quote.clientRequestMessage || '';
        this.form.patchValue({ clientId: quote.clientId, vehicleId: quote.vehicleId || '', validUntil: quote.validUntil?.split('T')[0] || '', notes: quote.notes || '' });
        if (quote.clientId) {
          this.clientMode = 'existing';
          this.vehicleService.getByClient(garageId, quote.clientId, quote.vehicleId).pipe(takeUntil(this.destroy$)).subscribe({ next: (vehicles) => { this.vehicles = vehicles; if (quote.vehicleId) this.vehicleMode = 'existing'; } });
        }
        if (quote.lines?.length) quote.lines.forEach(line => this.lines.push(this.fb.group({ description: [line.description || '', Validators.required], quantity: [line.quantity || 1, [Validators.required, Validators.min(0.01)]], unitPriceHt: [line.unitPriceHt || 0, [Validators.required, Validators.min(0)]], tvaRate: [line.tvaRate ?? this.defaultTvaRate, Validators.required], lineType: [line.lineType || 'PART', Validators.required] })));
      },
      error: () => this.error = 'Erreur lors du chargement du devis'
    });
  }

  setClientMode(mode: 'existing' | 'new'): void {
    this.clientMode = mode;
    this.vehicles = [];
    this.vehicleMode = 'none';
    this.form.patchValue({ clientId: '', vehicleId: '' });
    if (mode === 'new') this.newClientForm.reset();
  }

  setVehicleMode(mode: 'none' | 'existing' | 'new'): void {
    this.vehicleMode = mode;
    this.form.patchValue({ vehicleId: '' });
    if (mode === 'new') this.newVehicleForm.reset();
  }

  get lines(): FormArray { return this.form.get('lines') as FormArray; }
  getSelectedClientName(): string { const id=this.form.get('clientId')?.value; const c=this.clients.find(x=>x.id===id); return c ? `${c.firstName} ${c.lastName}` : "-"; }
  getSelectedVehicleName(): string { const id=this.form.get('vehicleId')?.value; const v=this.vehicles.find(x=>x.id===id); return v ? `${vehicleIdentifier(v)} - ${v.brand} ${v.model}` : "-"; }

  getSelectedClient(): Client | undefined { return this.clients.find(c => c.id === this.form.get('clientId')?.value); }
  clearClient(): void { this.form.patchValue({ clientId: '', vehicleId: '' }); this.vehicles = []; this.vehicleMode = 'none'; }
  selectVehicle(v: Vehicle): void { this.form.patchValue({ vehicleId: v.id }); this.vehicleMode = 'existing'; }
  isVehicleSelected(v: Vehicle): boolean { return this.form.get('vehicleId')?.value === v.id; }
  getVehicleLabel(v: Vehicle): string { return [v.brand, v.model].filter(Boolean).join(' ') || vehicleIdentifier(v) || '—'; }
  getSelectedVehicle(): Vehicle | undefined { return this.vehicles.find(v => v.id === this.form.get('vehicleId')?.value); }

  onClientChange(): void {
    const clientId = this.form.get('clientId')?.value;
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) { this.vehicles = []; this.vehicleMode = 'none'; return; }
    this.vehicleService.getByClient(garageId, clientId).pipe(takeUntil(this.destroy$)).subscribe({
      next: (vehicles) => {
        this.vehicles = vehicles;
        this.vehicleMode = vehicles.length > 0 ? 'existing' : 'none';
        // Un seul véhicule : c'est forcément celui-là.
        this.form.patchValue({ vehicleId: vehicles.length === 1 ? vehicles[0].id : '' });
      }
    });
  }

  addLine(): void { this.lines.push(this.fb.group({ description: ['', Validators.required], quantity: [1, [Validators.required, Validators.min(0.01)]], unitPriceHt: [0, [Validators.required, Validators.min(0)]], tvaRate: [this.defaultTvaRate, Validators.required], lineType: ['PART', Validators.required] })); }
  addFromCatalog(item: WorkshopCatalogItem): void { this.lines.push(this.fb.group({ description: [item.name, Validators.required], quantity: [1, [Validators.required, Validators.min(0.01)]], unitPriceHt: [item.defaultPriceHt ?? 0, [Validators.required, Validators.min(0)]], tvaRate: [item.tvaRate ?? this.defaultTvaRate, Validators.required], lineType: [item.lineType || 'PART', Validators.required] })); }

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
  getLineHt(index: number): number { const l = this.lines.at(index); return (l.get('quantity')?.value || 0) * (l.get('unitPriceHt')?.value || 0); }
  getLineTtc(index: number): number { const ht = this.getLineHt(index); const tva = this.lines.at(index).get('tvaRate')?.value || 0; return ht * (1 + tva / 100); }
  getTotalHt(): number { return this.lines.controls.reduce((sum, _, i) => sum + this.getLineHt(i), 0); }
  getTotalTtc(): number { return this.lines.controls.reduce((sum, _, i) => sum + this.getLineTtc(i), 0); }
  getTotalTva(): number { return this.getTotalTtc() - this.getTotalHt(); }

  /** Le client était déjà connu : on reprend sa fiche, et le véhicule saisi s'il est nouveau. */
  useKnownClient(match: ClientMatch): void {
    const keepTypedVehicle = this.vehicleMode === 'new' && !match.matchedVehicleId;
    if (!this.clients.some(c => c.id === match.clientId)) {
      this.clients = [...this.clients, { id: match.clientId, firstName: match.firstName, lastName: match.lastName, phone: match.phone } as Client];
    }
    this.clientMode = 'existing';
    this.form.patchValue({ clientId: match.clientId, vehicleId: '' });
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.vehicleService.getByClient(garageId, match.clientId).subscribe(vehicles => {
      this.vehicles = vehicles;
      if (keepTypedVehicle) return;
      const vehicleId = match.matchedVehicleId ?? (vehicles.length === 1 ? vehicles[0].id : '');
      this.vehicleMode = vehicles.length > 0 ? 'existing' : 'none';
      this.form.patchValue({ vehicleId });
    });
  }

  /** Fiches créées même si la suite échoue : on les garde, sinon recommencer en créerait d'autres. */
  private keepCreatedClient(client: Client): void {
    if (this.clientMode !== 'new') return;
    this.clients = [...this.clients.filter(c => c.id !== client.id), client];
    this.clientMode = 'existing';
  }

  private keepCreatedVehicle(vehicle: Vehicle): void {
    this.form.patchValue({ vehicleId: vehicle.id });
    this.vehicles = [...this.vehicles.filter(v => v.id !== vehicle.id), vehicle];
    this.vehicleMode = 'existing';
  }

  onSubmit(): void {
    if (this.clientMode === 'new' && this.newClientForm.invalid) { this.newClientForm.markAllAsTouched(); return; }
    if (this.clientMode === 'existing' && !this.form.value.clientId) { this.error = 'Veuillez sélectionner un client.'; return; }
    if (this.vehicleMode === 'new' && this.newVehicleForm.invalid) { this.newVehicleForm.markAllAsTouched(); return; }
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }

    const garageId = this.authService.getGarageId(); if (!garageId) return;
    this.error = '';
    const plate = this.vehicleMode === 'new' ? this.newVehicleForm.value.registrationNumber : '';
    const newClient = this.newClientForm.value;
    this.knownClients.verify(
      this.clientMode === 'new' ? { name: `${newClient.firstName} ${newClient.lastName}`, phone: newClient.phone, plate } : { plate },
      this.form.value.clientId || null,
      () => this.createMissingRecords(garageId));
  }

  /** Crée le client et le véhicule saisis en ligne, puis enregistre le document. */
  private createMissingRecords(garageId: string): void {
    if (this.saving) return;
    this.saving = true;

    const clientId$ = this.clientMode === 'new'
      ? this.clientService.createClient(garageId, this.newClientForm.value)
      : of({ id: this.form.value.clientId } as Client);

    clientId$.pipe(
      switchMap((client) => {
        this.form.patchValue({ clientId: client.id });
        this.keepCreatedClient(client);
        if (this.vehicleMode === 'new') {
          const vehicleData = newVehiclePayload({ ...this.newVehicleForm.value, clientId: client.id }, this.isBike);
          return this.vehicleService.createVehicle(garageId, vehicleData).pipe(
            switchMap((vehicle) => { this.keepCreatedVehicle(vehicle); return of(null); })
          );
        }
        return of(null);
      })
    ).subscribe({
      next: () => this.saveQuote(garageId),
      error: (err) => { this.saving = false; this.error = err.error?.message || 'Erreur lors de la création.'; this.toastService.error(err.error?.message || 'Erreur lors de la création.'); }
    });
  }

  trackById = (i: number, item: any) => item?.id ?? i;
  trackByValue = (i: number, v: any) => v;
  trackByIndex = (i: number) => i;

  private saveQuote(garageId: string): void {
    const obs = this.isEditMode && this.quoteId
      ? this.quoteService.updateQuote(garageId, this.quoteId, this.form.value)
      : this.quoteService.createQuote(garageId, this.form.value);
    obs.subscribe({ next: (quote) => { localStorage.removeItem(this.DRAFT_KEY); this.toastService.success(this.isEditMode ? 'Devis mis à jour.' : 'Devis créé avec succès.'); this.router.navigate(['/quotes', quote.id]); }, error: (err) => { this.saving = false; this.error = err.error?.message || 'Une erreur est survenue.'; this.toastService.error(err.error?.message || 'Une erreur est survenue.'); } });
  }
}
