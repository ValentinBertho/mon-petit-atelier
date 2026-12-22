import { Component, ElementRef, EventEmitter, Input, OnDestroy, OnInit, Output, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Subject, takeUntil } from 'rxjs';
import { Garage, WorkshopCatalogItem, WorkshopCatalogItemRequest } from '../../../core/models/garage.model';
import { serviceCategoriesFor, serviceCategoryLabel } from '../../../core/models/service-categories';
import { AuthService } from '../../../core/services/auth.service';
import { GarageService } from '../../../core/services/garage.service';
import { ModuleService } from '../../../core/services/module.service';
import { ConfirmDialogService } from '../../../shared/services/confirm-dialog.service';
import { ToastService } from '../../../shared/components/toast/toast.service';
import { LINE_TYPES, LineType, duplicateNames, htFromTtc, lineTypeLabel, normalizeName, ttcFromHt } from './price-list';

/**
 * Tarifs de l'atelier : une ligne, un prix, repris à la réservation, au devis, à la réparation et à
 * la facture. Le prix se saisit TTC ou HT, l'autre se calcule.
 */
@Component({
  selector: 'app-price-list',
  standalone: true,
  imports: [DecimalPipe, FormsModule, ReactiveFormsModule],
  templateUrl: './price-list.component.html',
  styleUrl: './price-list.component.scss'
})
export class PriceListComponent implements OnInit, OnDestroy {
  @Input() garage: Garage | null = null;
  @Output() countChange = new EventEmitter<number>();

  private host = inject<ElementRef<HTMLElement>>(ElementRef);
  private fb = inject(FormBuilder);
  private garageService = inject(GarageService);
  private authService = inject(AuthService);
  private confirmService = inject(ConfirmDialogService);
  private toastService = inject(ToastService);
  moduleService = inject(ModuleService);

  private readonly destroy$ = new Subject<void>();

  readonly lineTypes = LINE_TYPES;
  readonly lineTypeLabel = lineTypeLabel;
  readonly categoryLabel = serviceCategoryLabel;

  items: WorkshopCatalogItem[] = [];
  duplicates: string[] = [];
  loading = true;
  loadFailed = false;
  saving = false;
  query = '';
  editing: WorkshopCatalogItem | null = null;
  showForm = false;
  /** Le dernier prix saisi fait foi : c'est lui qui est envoyé, l'API calcule l'autre. */
  private typedPrice: 'ttc' | 'ht' = 'ttc';

  form = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(255)]],
    description: ['', Validators.maxLength(1000)],
    lineType: ['OTHER' as LineType, Validators.required],
    priceTtc: [null as number | null, Validators.min(0)],
    priceHt: [null as number | null, Validators.min(0)],
    tvaRate: [20, Validators.required],
    bookable: [true],
    durationMinutes: [60 as number | null, [Validators.min(5), Validators.max(1440)]],
    category: [null as string | null],
  });

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  get vatExempt(): boolean { return !!this.garage?.vatExempt; }
  get categories() { return serviceCategoriesFor(this.garage?.garageType); }

  /** Les taux de l'atelier, plus celui de la ligne modifiée s'il n'y figure plus. */
  get rates(): number[] {
    const rates = this.garage?.allowedTvaRates?.length ? this.garage.allowedTvaRates : [20, 10, 5.5, 0];
    return [...new Set([...rates.map(Number), Number(this.form.value.tvaRate ?? 20)])].sort((a, b) => b - a);
  }

  get groups(): { title: string; items: WorkshopCatalogItem[] }[] {
    const q = normalizeName(this.query);
    const found = q ? this.items.filter(i => normalizeName(`${i.name} ${i.description ?? ''}`).includes(q)) : this.items;
    return [
      { title: 'Proposés en rendez-vous', items: found.filter(i => i.bookable) },
      { title: 'Pour les devis, réparations et factures seulement', items: found.filter(i => !i.bookable) },
    ].filter(g => g.items.length > 0);
  }

  load(): void {
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.loadFailed = false;
    this.garageService.getCatalogItems(garageId, true).pipe(takeUntil(this.destroy$)).subscribe({
      next: items => {
        this.items = items;
        this.duplicates = duplicateNames(items);
        this.loading = false;
        this.countChange.emit(items.length);
      },
      error: () => { this.loading = false; this.loadFailed = true; }
    });
  }

  add(): void {
    this.editing = null;
    this.typedPrice = 'ttc';
    this.form.reset({
      name: '', description: '', lineType: 'OTHER', priceTtc: null, priceHt: null,
      tvaRate: this.vatExempt ? 0 : Number(this.garage?.defaultTvaRate ?? 20),
      bookable: this.moduleService.hasBooking, durationMinutes: 60, category: null
    });
    this.openForm();
  }

  edit(item: WorkshopCatalogItem): void {
    this.editing = item;
    this.typedPrice = item.bookable ? 'ttc' : 'ht';
    this.form.reset({
      name: item.name, description: item.description ?? '', lineType: item.lineType,
      priceTtc: item.priceTtc, priceHt: item.defaultPriceHt, tvaRate: Number(item.tvaRate),
      bookable: item.bookable, durationMinutes: item.durationMinutes ?? 60, category: item.category ?? null
    });
    this.openForm();
  }

  /** Sur téléphone, la ligne touchée peut être loin sous le haut du formulaire. */
  private openForm(): void {
    this.showForm = true;
    setTimeout(() => this.host.nativeElement.scrollIntoView({ block: 'start' }));
  }

  close(): void {
    this.showForm = false;
    this.editing = null;
  }

  /** Une pièce ou de la main d'œuvre ne se réserve pas : décoché d'office à la création. */
  chooseType(type: LineType): void {
    this.form.patchValue({ lineType: type });
    if (!this.editing) this.form.patchValue({ bookable: type === 'OTHER' && this.moduleService.hasBooking });
  }

  onTtcTyped(): void {
    this.typedPrice = 'ttc';
    this.syncPrices();
  }

  onHtTyped(): void {
    this.typedPrice = 'ht';
    this.syncPrices();
  }

  syncPrices(): void {
    const { priceTtc, priceHt, tvaRate } = this.form.getRawValue();
    const rate = Number(tvaRate ?? 0);
    if (this.typedPrice === 'ttc') {
      this.form.patchValue({ priceHt: priceTtc == null ? null : htFromTtc(priceTtc, rate) });
    } else {
      this.form.patchValue({ priceTtc: priceHt == null ? null : ttcFromHt(priceHt, rate) });
    }
  }

  save(): void {
    const v = this.form.getRawValue();
    const priced = v.priceTtc != null;
    if (this.form.invalid || (!v.bookable && !priced) || (v.bookable && !v.durationMinutes)) {
      this.form.markAllAsTouched();
      this.toastService.error(this.form.controls.name.invalid ? 'Indiquez le nom.'
        : !v.bookable && !priced ? 'Indiquez le prix.'
        : v.bookable && !v.durationMinutes ? 'Indiquez la durée du rendez-vous.'
        : 'Vérifiez le prix et la durée.');
      return;
    }
    this.send(this.editing, {
      name: v.name!.trim(),
      description: v.description || undefined,
      lineType: v.lineType!,
      tvaRate: Number(v.tvaRate),
      ...(this.typedPrice === 'ttc' ? { priceTtc: v.priceTtc } : { defaultPriceHt: v.priceHt }),
      active: this.editing?.active ?? true,
      bookable: !!v.bookable,
      durationMinutes: v.bookable ? v.durationMinutes : (this.editing?.durationMinutes ?? null),
      category: v.category
    }, this.editing ? 'Tarif mis à jour.' : 'Tarif ajouté.');
  }

  toggleActive(item: WorkshopCatalogItem): void {
    this.send(item, {
      name: item.name, description: item.description, lineType: item.lineType, tvaRate: item.tvaRate,
      ...(item.bookable ? { priceTtc: item.priceTtc } : { defaultPriceHt: item.defaultPriceHt }),
      active: !item.active, bookable: item.bookable,
      durationMinutes: item.durationMinutes, category: item.category
    }, item.active ? 'Tarif désactivé : il n\'est plus proposé.' : 'Tarif réactivé.');
  }

  async remove(item: WorkshopCatalogItem): Promise<void> {
    if (!await this.confirmService.confirm(`Supprimer « ${item.name} » de vos tarifs ?`)) return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.garageService.deleteCatalogItem(garageId, item.id).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => { this.toastService.success('Tarif supprimé.'); this.close(); this.load(); },
      error: err => this.toastService.error(err?.error?.message || 'Le tarif n\'a pas pu être supprimé.')
    });
  }

  private send(item: WorkshopCatalogItem | null, request: WorkshopCatalogItemRequest, done: string): void {
    const garageId = this.authService.getGarageId();
    if (!garageId || this.saving) return;
    this.saving = true;
    const call = item
      ? this.garageService.updateCatalogItem(garageId, item.id, request)
      : this.garageService.addCatalogItem(garageId, request);
    call.pipe(takeUntil(this.destroy$)).subscribe({
      next: () => { this.saving = false; this.toastService.success(done); this.close(); this.load(); },
      error: err => {
        this.saving = false;
        this.toastService.error(err?.error?.message || 'Le tarif n\'a pas pu être enregistré.');
      }
    });
  }
}
