import { Component, OnInit, inject, ViewChild } from '@angular/core';
import { CommonModule, DatePipe } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { forkJoin, switchMap, of } from 'rxjs';

import { AppointmentService } from '../../../core/services/appointment.service';
import { ClosureDayService } from '../../../core/services/closure-day.service';
import { GarageService } from '../../../core/services/garage.service';
import { ClientService } from '../../../core/services/client.service';
import { VehicleService } from '../../../core/services/vehicle.service';
import { MechanicService } from '../../../core/services/mechanic.service';
import { AuthService } from '../../../core/services/auth.service';
import { ClientMatch } from '../../../core/models/counter-intake.model';
import { KnownClientsComponent } from '../../../shared/components/known-clients/known-clients.component';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { SearchableSelectComponent, SelectOption } from '../../../shared/components/searchable-select/searchable-select.component';
import { SpinnerComponent } from '../../../shared/components';
import { CarSideComponent } from '../../../shared/illustrations/car-side.component';

import { TimeSlot, Appointment } from '../../../core/models/appointment.model';
import { GarageServiceModel } from '../../../core/models/garage.model';
import { Client } from '../../../core/models/client.model';
import { Vehicle } from '../../../core/models/vehicle.model';
import { BIKE_TYPES, bikeIdentificationValidator, newVehiclePayload, vehicleIdentifier } from '../../../core/models/bike-types';

@Component({
  selector: 'app-appointment-new',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    SearchableSelectComponent,
    KnownClientsComponent,
    SpinnerComponent,
    CarSideComponent,
  ],
  templateUrl: './appointment-new.component.html',
  styleUrl: './appointment-new.component.scss',
})
export class AppointmentNewComponent implements OnInit {
  private fb                 = inject(FormBuilder);
  private appointmentService = inject(AppointmentService);
  private garageService      = inject(GarageService);
  private clientService      = inject(ClientService);
  private vehicleService     = inject(VehicleService);
  private mechanicService    = inject(MechanicService);
  private closureDayService  = inject(ClosureDayService);
  private authService        = inject(AuthService);
  /** Atelier vélo : le nouveau véhicule est un vélo (type, marque, n° de série), sans plaque. */
  readonly isBike = this.authService.isBikeWorkshop();
  readonly bikeTypes = BIKE_TYPES;
  readonly vehicleIdentifier = vehicleIdentifier;
  private router             = inject(Router);
  private route              = inject(ActivatedRoute);
  private toastService       = inject(ToastService);

  // ── Forms ─────────────────────────────────────────────────────────────────
  @ViewChild(KnownClientsComponent, { static: true }) knownClients!: KnownClientsComponent;

  form!: FormGroup;
  newClientForm!: FormGroup;
  newVehicleForm!: FormGroup;

  // ── Reference data ────────────────────────────────────────────────────────
  services: GarageServiceModel[] = [];
  clients: Client[]              = [];
  vehicles: Vehicle[]            = [];
  mechanics: any[]               = [];
  availableSlots: TimeSlot[]     = [];

  // ── State ─────────────────────────────────────────────────────────────────
  selectedDate = '';
  saving       = false;
  confirming   = false;
  error        = '';
  loadingSlots = false;
  /** Jours fermés et leur motif : « 2026-12-25 » → « Noël ». */
  private closures = new Map<string, string>();
  minDate      = '';
  submitted    = false;

  /** 'existing' | 'new' */
  clientMode: 'existing' | 'new' = 'existing';
  /** 'none' | 'existing' | 'new' */
  vehicleMode: 'none' | 'existing' | 'new' = 'none';

  // ── Gantt / week strip ────────────────────────────────────────────────────
  weekOffset      = 0;
  dayAppointments: Appointment[] = [];
  loadingDayAppts = false;

  readonly GANTT_START_H = 8;
  readonly GANTT_END_H   = 18;
  readonly HOUR_HEIGHT   = 38;
  readonly ganttHours    = Array.from({ length: 10 }, (_, i) => i + this.GANTT_START_H);

  // ── UI toggles ────────────────────────────────────────────────────────────
  showAdvancedOptions = false;
  /** Visual-only — no backend field yet */
  selectedPontIndex: number | null = null;
  readonly ponts = ['Pont 1', 'Pont 2', 'Pont 3'];

  fuelTypes = ['ESSENCE', 'DIESEL', 'HYBRIDE', 'ELECTRIQUE', 'GPL', 'AUTRE'];

  // ── Computed ──────────────────────────────────────────────────────────────
  get clientOptions(): SelectOption[] {
    return this.clients.map(c => ({ id: c.id, label: `${c.firstName} ${c.lastName}` }));
  }

  get hasClientIdentified(): boolean {
    return this.clientMode === 'new'
      ? !!(this.newClientForm.get('firstName')?.value?.length)
      : !!this.form.get('clientId')?.value;
  }

  get selectedService(): GarageServiceModel | undefined {
    return this.services.find(s => s.id === this.form.get('serviceId')?.value);
  }

  get selectedServiceDuration(): number {
    return this.selectedService?.durationMinutes ?? 60;
  }

  /** Ce qu'il reste à remplir, dans l'ordre de l'écran. */
  get missingFields(): string[] {
    const client = this.clientMode === 'new'
      ? !!(this.newClientForm.get('firstName')?.valid && this.newClientForm.get('lastName')?.valid)
      : !!this.form.get('clientId')?.value;
    const vehicle = this.vehicleMode !== 'new' || this.newVehicleForm.valid;
    return [
      client ? '' : this.clientMode === 'new' ? 'le prénom et le nom du client' : 'le client',
      vehicle ? '' : this.isBike ? 'la marque ou le numéro de série du vélo' : 'l\'immatriculation du véhicule',
      this.form.get('serviceId')?.value ? '' : 'la prestation',
      this.form.get('startTime')?.value ? '' : 'le créneau',
    ].filter(Boolean);
  }

  // Section validation states (used for red-ring highlight after submit attempt)
  get section01Invalid(): boolean { return this.submitted && !this.hasClientIdentified; }
  get section03Invalid(): boolean { return this.submitted && !this.form.get('serviceId')?.value; }
  get slotInvalid():      boolean { return this.submitted && !this.form.get('startTime')?.value; }

  // ── Week strip ────────────────────────────────────────────────────────────
  get weekDays(): { date: Date; dateStr: string; label: string; dayName: string; isToday: boolean; isSelected: boolean; isPast: boolean }[] {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const base = new Date(today);
    const dow = today.getDay() || 7; // 1=Mon…7=Sun
    base.setDate(today.getDate() - dow + 1 + this.weekOffset * 7);
    const names = ['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'];
    return Array.from({ length: 7 }, (_, i) => {
      const d = new Date(base);
      d.setDate(base.getDate() + i);
      d.setHours(0, 0, 0, 0);
      const dateStr = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
      return {
        date:       d,
        dateStr,
        label:      String(d.getDate()),
        dayName:    names[i],
        isToday:    d.getTime() === today.getTime(),
        isSelected: dateStr === this.selectedDate,
        isPast:     d < today,
      };
    });
  }

  get weekRangeLabel(): string {
    const days = this.weekDays;
    const first = days[0].date;
    const last  = days[6].date;
    const fmt   = (d: Date) => d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'short' });
    return `${fmt(first)} — ${fmt(last)}`;
  }

  // ── Lifecycle ─────────────────────────────────────────────────────────────
  ngOnInit(): void {
    const today   = new Date();
    this.minDate  = `${today.getFullYear()}-${String(today.getMonth()+1).padStart(2,'0')}-${String(today.getDate()).padStart(2,'0')}`;

    this.form = this.fb.group({
      serviceId:   ['', Validators.required],
      clientId:    [''],
      vehicleId:   [''],
      startTime:   ['', Validators.required],
      clientNotes: [''],
      mechanicId:  [''],
    });

    this.newClientForm = this.fb.group({
      firstName: ['', [Validators.required, Validators.minLength(2)]],
      lastName:  ['', [Validators.required, Validators.minLength(2)]],
      phone:     [''],
      email:     ['', Validators.email],
    });

    this.newVehicleForm = this.fb.group({
      registrationNumber: ['', this.isBike ? [] : Validators.required],
      serialNumber: [''],
      bikeType: [''],
      brand:   [''],
      model:   [''],
      year:    [null],
      fuelType:[''],
    }, { validators: this.isBike ? [bikeIdentificationValidator as any] : [] });

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.garageService.getServices(garageId).subscribe({
      next: (s) => (this.services = s.filter(x => x.active)),
    });
    this.clientService.getClients(garageId, 0, 1000).subscribe({
      next: (data) => (this.clients = data.content || []),
    });
    forkJoin([this.closureDayService.getHolidays(garageId), this.closureDayService.getClosureDays(garageId)]).subscribe({
      next: ([holidays, days]) => {
        holidays.filter(h => !h.open).forEach(h => this.closures.set(h.nextDate, h.label));
        days.forEach(d => this.closures.set(d.closureDate, d.reason || 'jour de fermeture'));
      },
      error: () => {},
    });
    this.mechanicService.getMechanics(garageId).subscribe({
      next: (data) => (this.mechanics = data || []),
    });

    // Pre-fill client from query param (CRM integration)
    const preClientId = this.route.snapshot.queryParamMap.get('clientId');
    if (preClientId) {
      this.form.patchValue({ clientId: preClientId });
      this.onClientSelect(preClientId);
    }

    // Pre-select today in the week strip
    this.selectedDate = this.minDate;
  }

  // ── Section 01: client ────────────────────────────────────────────────────
  setClientMode(mode: 'existing' | 'new'): void {
    this.clientMode = mode;
    this.vehicles   = [];
    this.vehicleMode = 'none';
    this.form.patchValue({ clientId: '', vehicleId: '' });
    if (mode === 'new') this.newClientForm.reset();
  }

  onClientSelect(clientId: string): void {
    this.form.patchValue({ clientId, vehicleId: '' });
    this.vehicleMode = 'none';
    const garageId = this.authService.getGarageId();
    if (!garageId || !clientId) { this.vehicles = []; return; }

    this.vehicleService.getByClient(garageId, clientId).subscribe({
      next: (v) => {
        this.vehicles    = v;
        if (v.length > 0) this.vehicleMode = 'existing';
        if (v.length === 1) this.form.patchValue({ vehicleId: v[0].id });
      },
    });
  }

  clearClient(): void {
    this.form.patchValue({ clientId: '', vehicleId: '' });
    this.vehicles    = [];
    this.vehicleMode = 'none';
  }

  getSelectedClient(): Client | undefined {
    return this.clients.find(c => c.id === this.form.get('clientId')?.value);
  }

  // ── Section 02: vehicle ───────────────────────────────────────────────────
  setVehicleMode(mode: 'none' | 'existing' | 'new'): void {
    this.vehicleMode = mode;
    this.form.patchValue({ vehicleId: '' });
    if (mode === 'new') this.newVehicleForm.reset();
  }

  selectVehicle(v: Vehicle): void {
    this.vehicleMode = 'existing';
    this.form.patchValue({ vehicleId: v.id });
  }

  isVehicleSelected(v: Vehicle): boolean {
    return this.form.get('vehicleId')?.value === v.id;
  }

  // ── Section 03: prestation ────────────────────────────────────────────────
  selectService(s: GarageServiceModel): void {
    this.form.patchValue({ serviceId: s.id, startTime: '' });
    this.onServiceOrDateChange();
  }

  // ── Section 04: affectation ───────────────────────────────────────────────
  selectMechanic(id: string): void {
    const current = this.form.get('mechanicId')?.value;
    this.form.patchValue({ mechanicId: current === id ? '' : id });
  }

  isMechanicSelected(id: string): boolean {
    return this.form.get('mechanicId')?.value === id;
  }

  selectPont(index: number): void {
    this.selectedPontIndex = this.selectedPontIndex === index ? null : index;
  }

  // ── Slot & Gantt ──────────────────────────────────────────────────────────
  onServiceOrDateChange(): void {
    const serviceId = this.form.get('serviceId')?.value;
    if (!serviceId || !this.selectedDate) return;

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.loadingSlots = true;
    this.form.patchValue({ startTime: '' });
    this.appointmentService.getAvailableSlots(garageId, this.selectedDate, serviceId).subscribe({
      next:  (slots) => { this.availableSlots = slots; this.loadingSlots = false; },
      error: ()      => { this.loadingSlots = false; },
    });
    this.loadDayAppointments();
  }

  selectSlot(slot: TimeSlot): void {
    if (!slot.available) return;
    this.form.patchValue({ startTime: slot.startTime });
  }

  isSlotSelected(slot: TimeSlot): boolean {
    return this.form.get('startTime')?.value === slot.startTime;
  }

  selectDay(day: { dateStr: string; isPast: boolean }): void {
    if (day.isPast) return;
    this.selectedDate = day.dateStr;
    this.onServiceOrDateChange();
    if (!this.form.get('serviceId')?.value) this.loadDayAppointments();
  }

  prevWeek(): void { this.weekOffset--; }
  nextWeek(): void { this.weekOffset++; }

  loadDayAppointments(): void {
    if (!this.selectedDate) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadingDayAppts = true;
    this.appointmentService.getAppointments(garageId, this.selectedDate).subscribe({
      next:  (a) => { this.dayAppointments = a || []; this.loadingDayAppts = false; },
      error: ()  => { this.dayAppointments = [];      this.loadingDayAppts = false; },
    });
  }

  // ── Gantt positioning helpers ─────────────────────────────────────────────
  private isoToMinutes(iso: string): number {
    const d = new Date(iso);
    return d.getHours() * 60 + d.getMinutes();
  }

  getApptTop(appt: Appointment): number {
    const mins = this.isoToMinutes(appt.startTime);
    return Math.max(0, (mins - this.GANTT_START_H * 60) * this.HOUR_HEIGHT / 60);
  }

  getApptHeight(appt: Appointment): number {
    const start = this.isoToMinutes(appt.startTime);
    const end   = this.isoToMinutes(appt.endTime);
    return Math.max(18, (end - start) * this.HOUR_HEIGHT / 60);
  }

  getSlotTop(slot: TimeSlot): number {
    const mins = this.isoToMinutes(slot.startTime);
    return Math.max(0, (mins - this.GANTT_START_H * 60) * this.HOUR_HEIGHT / 60);
  }

  getSlotHeight(): number {
    return Math.max(18, this.selectedServiceDuration * this.HOUR_HEIGHT / 60);
  }

  getSelectedSlotTop(): number {
    const val = this.form.get('startTime')?.value;
    if (!val) return 0;
    return this.getSlotTop({ startTime: val, endTime: val, available: true });
  }

  get lunchTop():    number { return (12 - this.GANTT_START_H) * this.HOUR_HEIGHT; }
  get lunchHeight(): number { return 2 * this.HOUR_HEIGHT; }
  get ganttHeight(): number { return (this.GANTT_END_H - this.GANTT_START_H) * this.HOUR_HEIGHT; }

  get morningSlots(): TimeSlot[] {
    return this.availableSlots.filter(s => new Date(s.startTime).getHours() < 13);
  }

  get afternoonSlots(): TimeSlot[] {
    return this.availableSlots.filter(s => new Date(s.startTime).getHours() >= 13);
  }

  /** Pourquoi l'atelier est fermé le jour choisi, `null` s'il ouvre. */
  get closedReason(): string | null {
    return this.closures.get(this.selectedDate) ?? null;
  }

  get hasNoAvailableSlots(): boolean {
    return !this.loadingSlots && this.availableSlots.length === 0 && !!this.selectedDate && !!this.form.get('serviceId')?.value;
  }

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

  // ── Submit ────────────────────────────────────────────────────────────────
  onSubmit(confirm = false): void {
    this.submitted = true;
    this.error = '';
    const missing = this.missingFields;
    if (missing.length > 0) {
      this.form.markAllAsTouched();
      if (this.clientMode === 'new') this.newClientForm.markAllAsTouched();
      if (this.vehicleMode === 'new') this.newVehicleForm.markAllAsTouched();
      this.error = `Il manque : ${missing.join(', ')}.`;
      return;
    }
    if (this.clientMode === 'new' && this.newClientForm.invalid) {
      this.newClientForm.markAllAsTouched();
      this.error = 'L\'adresse e-mail du client n\'est pas valide.';
      return;
    }

    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    const newClient = this.newClientForm.value;
    const plate = this.vehicleMode === 'new' ? this.newVehicleForm.value.registrationNumber : '';
    this.knownClients.verify(
      this.clientMode === 'new' ? { name: `${newClient.firstName} ${newClient.lastName}`, phone: newClient.phone, plate } : { plate },
      this.form.value.clientId || null,
      () => this.createMissingRecords(garageId, confirm));
  }

  /** Crée le client et le véhicule saisis en ligne, puis le rendez-vous. */
  private createMissingRecords(garageId: string, confirm: boolean): void {
    if (this.saving || this.confirming) return;
    this.saving     = !confirm;
    this.confirming = confirm;

    const clientId$ = this.clientMode === 'new'
      ? this.clientService.createClient(garageId, { ...this.newClientForm.value, consentGiven: true })
      : of({ id: this.form.value.clientId } as Client);

    clientId$.pipe(
      switchMap((client) => {
        this.form.patchValue({ clientId: client.id });
        this.keepCreatedClient(client);
        if (this.vehicleMode === 'new') {
          const vData = newVehiclePayload({ ...this.newVehicleForm.value, clientId: client.id }, this.isBike);
          return this.vehicleService.createVehicle(garageId, vData).pipe(
            switchMap((v) => { this.keepCreatedVehicle(v); return of(null); })
          );
        }
        return of(null);
      })
    ).subscribe({
      next:  () => this.saveAppointment(garageId, confirm),
      error: (err) => {
        this.saving = this.confirming = false;
        this.error = err.error?.message || 'Erreur lors de la création.';
        this.toastService.error(this.error);
      },
    });
  }

  private saveAppointment(garageId: string, confirm: boolean): void {
    const payload = {
      serviceId:   this.form.value.serviceId,
      clientId:    this.form.value.clientId    || null,
      vehicleId:   this.form.value.vehicleId   || null,
      startTime:   this.form.value.startTime,
      clientNotes: this.form.value.clientNotes,
      mechanicId:  this.form.value.mechanicId  || null,
    };

    this.appointmentService.createAppointment(garageId, payload).subscribe({
      next: (appt) => {
        if (confirm) {
          this.appointmentService.confirmAppointment(garageId, appt.id).subscribe({
            next:  () => { this.toastService.success('Rendez-vous confirmé.'); this.router.navigate(['/appointments', appt.id]); },
            error: () => { this.toastService.success('Rendez-vous créé.'); this.router.navigate(['/appointments', appt.id]); },
          });
        } else {
          this.toastService.success('Rendez-vous enregistré, à confirmer.');
          this.router.navigate(['/appointments', appt.id]);
        }
      },
      error: (err) => {
        this.saving = this.confirming = false;
        this.error = err.error?.message || 'Une erreur est survenue.';
        this.toastService.error(this.error);
        // Créneau pris ou passé entre-temps : on montre les heures encore libres.
        this.onServiceOrDateChange();
      },
    });
  }

  cancel(): void {
    this.router.navigate(['/appointments']);
  }

  // ── Template helpers ──────────────────────────────────────────────────────
  getVehicleLabel(v: Vehicle): string {
    return [v.brand, v.model].filter(Boolean).join(' ') || 'Véhicule';
  }

  trackById = (_: number, item: any) => item?.id ?? _;
}
