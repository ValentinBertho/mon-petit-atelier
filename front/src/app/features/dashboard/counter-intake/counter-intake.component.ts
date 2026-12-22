import { Component, ElementRef, EventEmitter, HostListener, OnDestroy, OnInit, Output, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Subject, catchError, debounceTime, of, switchMap, takeUntil } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { ClientService } from '../../../core/services/client.service';
import {
  ClientMatch, CounterIntakeRequest, CounterTarget, NewVehicleInput, describeMatch, describeVehicle, parseVehicleText, splitFullName,
} from '../../../core/models/counter-intake.model';
import { KnownClientsComponent } from '../../../shared/components/known-clients/known-clients.component';
import { ToastService } from '../../../shared/components/toast/toast.service';

type Field = 'name' | 'phone' | 'vehicle';

/** « Accueil rapide » : quatre champs, puis un devis ou une réparation commencée. */
@Component({
  selector: 'app-counter-intake',
  standalone: true,
  imports: [CommonModule, FormsModule, KnownClientsComponent],
  templateUrl: './counter-intake.component.html',
  styleUrl: './counter-intake.component.scss',
})
export class CounterIntakeComponent implements OnInit, OnDestroy {
  @Output() closed = new EventEmitter<void>();
  @ViewChild('nameInput') nameInput?: ElementRef<HTMLInputElement>;
  @ViewChild(KnownClientsComponent, { static: true }) knownClients!: KnownClientsComponent;

  private authService = inject(AuthService);
  private clientService = inject(ClientService);
  private toastService = inject(ToastService);
  private router = inject(Router);
  readonly describe = describeMatch;
  private readonly destroy$ = new Subject<void>();
  private readonly typed$ = new Subject<string>();

  private readonly garageType = this.authService.getCurrentUser()?.garageType;
  /** Atelier auto et vélo : on demande lequel, une marque ne suffit pas à le deviner. */
  readonly asksVehicleKind = this.garageType === 'MULTI';
  bike = this.authService.isBikeWorkshop();

  name = '';
  phone = '';
  vehicleText = '';
  demand = '';

  suggestions: ClientMatch[] = [];
  activeField: Field | null = null;

  selected: ClientMatch | null = null;
  /** Véhicule choisi dans la fiche ; null = véhicule à saisir. */
  vehicleId: string | null = null;

  submitted: CounterTarget | null = null;
  saving: CounterTarget | null = null;
  error = '';

  ngOnInit(): void {
    this.typed$.pipe(
      debounceTime(250),
      switchMap(query => {
        const garageId = this.authService.getGarageId();
        if (!garageId || this.selected || query.trim().length < 2) return of([]);
        return this.clientService.lookupClients(garageId, query.trim()).pipe(catchError(() => of([])));
      }),
      takeUntil(this.destroy$),
    ).subscribe(matches => this.suggestions = this.selected ? [] : matches);
    setTimeout(() => this.nameInput?.nativeElement.focus());
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  get newVehicle(): NewVehicleInput {
    return parseVehicleText(this.vehicleText, this.bike);
  }

  get vehiclePreview(): string {
    return describeVehicle(this.newVehicle);
  }

  get vehicleWord(): string {
    return this.bike ? 'vélo' : 'véhicule';
  }

  /** Rendez-vous du jour, sauf s'il concerne un autre véhicule que celui choisi. */
  get appointment(): ClientMatch['appointment'] {
    const appointment = this.selected?.appointment ?? null;
    if (!appointment) return null;
    return !appointment.vehicleId || appointment.vehicleId === this.vehicleId ? appointment : null;
  }

  get nameError(): string {
    if (!this.submitted || this.selected || splitFullName(this.name)) return '';
    return this.name.trim() ? 'Ajoutez le prénom, ou « M. » ou « Mme ».' : 'Indiquez le nom du client.';
  }

  get vehicleError(): string {
    if (!this.submitted || this.vehicleId) return '';
    if (!this.vehicleText.trim()) {
      return this.submitted === 'REPAIR_ORDER' ? `Indiquez le ${this.vehicleWord} pour commencer.` : '';
    }
    return !this.bike && !this.newVehicle.registrationNumber ? 'Ajoutez la plaque, par exemple AB-123-CD Peugeot 208.' : '';
  }

  private get isEmpty(): boolean {
    return !this.selected && !(this.name + this.phone + this.vehicleText + this.demand).trim();
  }

  onTyped(field: Field, value: string): void {
    this.activeField = field;
    this.knownClients.clear();
    this.error = '';
    // Dans le champ véhicule, la plaque seule reconnaît mieux la fiche que « plaque marque modèle ».
    const plate = field === 'vehicle' ? this.newVehicle.registrationNumber : null;
    this.typed$.next(plate ?? value);
  }

  select(match: ClientMatch): void {
    // Un véhicule déjà saisi reste choisi : le client vient peut-être avec un autre que d'habitude.
    const hasTypedVehicle = !!this.vehicleText.trim();
    this.selected = match;
    this.suggestions = [];
    this.error = '';
    this.submitted = null;
    const usual = match.appointment?.vehicleId ?? (match.vehicles.length === 1 ? match.vehicles[0].id : null);
    this.vehicleId = match.matchedVehicleId ?? (hasTypedVehicle ? null : usual);
    if (this.vehicleId) this.vehicleText = '';
    if (!this.demand.trim() && this.appointment?.serviceName) this.demand = this.appointment.serviceName;
  }

  unselect(): void {
    this.selected = null;
    this.vehicleId = null;
    this.submitted = null;
    this.name = '';
    this.phone = '';
    setTimeout(() => this.nameInput?.nativeElement.focus());
  }

  /** Clic à côté ou Échap : rien ne se ferme si quelque chose est déjà saisi. */
  @HostListener('document:keydown.escape')
  dismiss(): void {
    if (this.isEmpty) this.closed.emit();
  }

  submit(target: CounterTarget): void {
    this.submitted = target;
    this.error = '';
    if (this.nameError || this.vehicleError || this.saving) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;

    this.suggestions = [];
    const plate = this.vehicleId ? undefined : this.newVehicle.registrationNumber ?? undefined;
    this.knownClients.verify(
      this.selected ? { plate } : { name: this.name, phone: this.phone, plate },
      this.selected?.clientId ?? null,
      confirmed => this.save(garageId, target, confirmed));
  }

  private save(garageId: string, target: CounterTarget, newClientConfirmed: boolean): void {
    this.saving = target;
    const request: CounterIntakeRequest = { target, demand: this.demand.trim() || undefined };
    if (this.selected) {
      request.clientId = this.selected.clientId;
      request.appointmentId = this.appointment?.id;
    } else {
      Object.assign(request, splitFullName(this.name));
      request.phone = this.phone.trim() || undefined;
      request.newClientConfirmed = newClientConfirmed;
    }
    if (this.vehicleId) request.vehicleId = this.vehicleId;
    else if (this.vehicleText.trim()) request.newVehicle = this.newVehicle;

    this.clientService.openCounterIntake(garageId, request).pipe(takeUntil(this.destroy$)).subscribe({
      next: result => {
        if (result.documentType === 'QUOTE') {
          this.toastService.success('Devis créé : ajoutez les lignes.');
          this.router.navigate(['/quotes', result.documentId, 'edit']);
        } else {
          this.toastService.success(result.alreadyOpen
            ? 'Ce rendez-vous avait déjà un ordre de réparation : le voici.'
            : 'Réparation commencée.');
          this.router.navigate(['/repair-orders', result.documentId]);
        }
        this.closed.emit();
      },
      error: err => this.fail(err),
    });
  }

  private fail(err: any): void {
    this.saving = null;
    this.error = err?.error?.message || 'L\'enregistrement a échoué. Rien n\'a été créé, vous pouvez réessayer.';
    this.toastService.error(this.error);
  }
}
